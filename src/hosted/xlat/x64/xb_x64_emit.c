/* Plain x86-64 lowering. RBX = context, RBP = temp arena, R12 = environment.
 * Every guest write is committed immediately. All calls see a 16-byte aligned stack.
 * RAX, RCX, RDX hold the first three operands. W32 temps are zero extended. */
#include "xb_x64.h"

_Static_assert(sizeof(uintptr_t) == 8, "the emitter runs in the LP64 loader");
_Static_assert(offsetof(xg_context, cpsr) < 128 && offsetof(xb_x64_env, addr) < 128,
               "fixed disp8 encodings need updating");

typedef struct {
	uint8_t *p;
	uint32_t n, cap;
	uint32_t pending[512]; /* rel32 operands form a linked list until the label is placed */
} writer;

static void byte(writer *w, uint8_t x)
{
	if (w->n < w->cap)
		w->p[w->n] = x;
	w->n++;
}

#define EMIT(...) do { const uint8_t bytes_[] = { __VA_ARGS__ }; \
	for (unsigned j_ = 0; j_ < sizeof bytes_; j_++) byte(w, bytes_[j_]); } while (0)

static void word(writer *w, uint32_t x)
{
	for (unsigned i = 0; i < 4; ++i)
		byte(w, x >> (8 * i));
}

static void call(writer *w, uintptr_t target)
{
	EMIT(0x49, 0xbb); /* movabs r11, target */
	word(w, target);
	word(w, target >> 32);
	EMIT(0x41, 0xff, 0xd3);
}

enum { AX, CX, DX, BX, SP, BP, SI, DI };
#define CTX(field) offsetof(xg_context, field)

/* mov reg,[base+disp] or the reverse. Only RBX and RBP bases. */
static void mov(writer *w, int store, int wide, unsigned reg, unsigned base, uint32_t disp)
{
	if (wide)
		byte(w, 0x48);
	EMIT(store ? 0x89 : 0x8b, (disp < 128 ? 0x40 : 0x80) | (reg << 3) | base);
	if (disp < 128)
		byte(w, disp);
	else
		word(w, disp);
}

static void load(writer *w, unsigned reg, xi_temp t)
{
	if (t)
		mov(w, 0, 1, reg, BP, 8u * t);
	else
		EMIT(0x31, 0xc0 | (reg * 9)); /* xor reg,reg */
}

static void imm(writer *w, unsigned reg, uint32_t value)
{
	byte(w, 0xb8 + reg);
	word(w, value);
}

static void slot(writer *w, const xi_op *o)
{
	unsigned s = o->a.imm, off, shift = 0;
	uint32_t mask = 0;
	int store = o->op == XI_SET || o->op == XI_SETS, wide = 0;
	if (o->op == XI_GETS || o->op == XI_SETS)
		off = CTX(d) + s * 4;
	else if (s >= XI_D0) {
		off = CTX(d) + (s - XI_D0) * 8;
		wide = 1;
	} else if (s < 15)
		off = CTX(r) + s * 4;
	else if (s == XI_FPSCR)
		off = CTX(fpscr);
	else if (s == XI_TPIDRURW || s == XI_TPIDRURO)
		off = s == XI_TPIDRURW ? CTX(tpidrurw) : CTX(tpidruro);
	else {
		off = CTX(cpsr);
		mask = s == XI_NZCV ? 0xf0000000u : s == XI_GE ? XG_CPSR_GE : s == XI_Q ? XG_CPSR_Q : XG_CPSR_E;
		shift = s == XI_E ? 9 : s == XI_Q ? 27 : 0;
	}
	if (!store)
		mov(w, 0, wide, AX, BX, off);
	if (mask) {
		if (store && shift)
			EMIT(0xc1, 0xe0, shift);
		byte(w, 0x25);
		word(w, mask);
		if (store) {
			mov(w, 0, 0, CX, BX, off);
			EMIT(0x81, 0xe1);
			word(w, ~mask);
			EMIT(0x09, 0xc8);
		} else if (shift)
			EMIT(0xc1, 0xe8, shift);
	}
	if (store)
		mov(w, 1, wide, AX, BX, off);
}

/* Capture all four flags before modifying any. ARM subtract sets C for no borrow. */
static void arithmetic_flags(writer *w, int sub)
{
	EMIT(0x0f,0x90,0xc2, 0x0f,sub ? 0x93 : 0x92,0xc1, /* seto dl, setnc/setc cl */
	     0x40,0x0f,0x94,0xc6, 0x40,0x0f,0x98,0xc7);   /* setz sil, sets dil */
	EMIT(0xc1,0xe2,28, 0x0f,0xb6,0xc9, 0xc1,0xe1,29, 0x09,0xca,
	     0xc1,0xe6,30, 0x09,0xf2, 0xc1,0xe7,31, 0x09,0xfa);
}

static void logic_flags(writer *w, const xi_op *o)
{
	EMIT(0x81,0xe2);
	word(w, o->src[1] ? XG_CPSR_V : XG_CPSR_V | XG_CPSR_C);
	if (o->src[1])
		EMIT(0x83,0xe1,1, 0xc1,0xe1,29, 0x09,0xca);
	if (o->a.imm)
		byte(w, 0x48);
	EMIT(0x85,0xc0, 0x0f,0x94,0xc1, 0x0f,0x98,0xc0, /* test; setz cl; sets al */
	     0xc1,0xe1,30, 0xc1,0xe0,31, 0x09,0xc8, 0x09,0xd0);
}

static uint32_t carry(uint32_t a, uint32_t n, uint32_t c, uint32_t kind)
{
	n &= 255;
	if (!n)
		return c & 1;
	if (kind == XD_SH_LSL)
		return n > 32 ? 0 : (a >> (32 - n)) & 1;
	if (kind == XD_SH_ASR && n > 32)
		return a >> 31;
	if (kind == XD_SH_LSR && n > 32)
		return 0;
	return (a >> ((n - 1) & 31)) & 1;
}

static void shift(writer *w, unsigned op)
{
	if (op == XI_ROR) {
		EMIT(0xd3,0xc8);
		return;
	}
	/* x86 masks CL to five bits. Clamp ASR, zero the input of oversized logical shifts. */
	imm(w, DX, op == XI_ASR ? 31 : 0);
	EMIT(0x80,0xf9,32, 0x0f,0x43,op == XI_ASR ? 0xca : 0xc2); /* cmp cl,32; cmovae */
	EMIT(0xd3,op == XI_ASR ? 0xf8 : op == XI_LSL ? 0xe0 : 0xe8);
}

/* The plain path uses checked accesses. An exchange callback performs the comparison and
 * store atomically. Failed accesses leave the guest's reservation untouched. */
static uint64_t access_guest(xb_x64_env *e, xg_context *ctx, uint32_t addr, uint64_t v, uint32_t desc)
{
	unsigned op = desc & 255, kind = (desc >> 8) & 255;
	unsigned size = kind <= XI_MEM_S8 ? 1 : kind <= XI_MEM_S16 ? 2 : kind == XI_MEM_U32 ? 4 : 8;
	uint32_t lo = 0, hi = 0;
	uint64_t value = 0;
	e->exc = 0;
	if (op == XI_STOREEX && (!ctx->excl_valid || ctx->excl_size != size || ctx->excl_addr != addr)) {
		ctx->excl_valid = 0;
		return 1;
	}
	e->addr = addr;
	if ((desc >> 16 & XI_MEMF_ALIGN) && (addr & (size - 1))) {
		e->exc = XG_EXC_ALIGN;
		return 0;
	}
	if (op == XI_STOREEX || op == XI_SWAP) {
		int compare = op == XI_STOREEX;
		value = compare ? ctx->excl_value : 0;
		if (e->exchange(e->user, addr, size, &value, v, compare))
			goto abort;
		if (compare) {
			ctx->excl_valid = 0;
			return value != ctx->excl_value;
		}
	} else if (op == XI_STORE) {
		if (e->write(e->user, addr, size > 4 ? 4 : size, (uint32_t)v) ||
		    (size == 8 && e->write(e->user, addr + 4, 4, v >> 32)))
			goto abort;
	} else {
		if (e->read(e->user, addr, size > 4 ? 4 : size, &lo) ||
		    (size == 8 && e->read(e->user, addr + 4, 4, &hi)))
			goto abort;
		if (kind == XI_MEM_S8)
			lo = (uint32_t)(int32_t)(int8_t)lo;
		if (kind == XI_MEM_S16)
			lo = (uint32_t)(int32_t)(int16_t)lo;
		value = lo | ((uint64_t)hi << 32);
		if (op == XI_LOADEX) {
			ctx->excl_addr = addr;
			ctx->excl_size = size;
			ctx->excl_value = value;
			ctx->excl_valid = 1;
		}
	}
	return value;
abort:
	e->exc = XG_EXC_DATA;
	if (size <= 4)
		for (unsigned j = 0; j < size; ++j)
			if (e->read(e->user, addr + j, 1, &lo)) {
				e->addr = addr + j;
				break;
			}
	return 0;
}

static void svc(xb_x64_env *e, xg_context *ctx, uint32_t n)
{
	if (e->svc)
		e->svc(e->user, ctx, n);
}

static void pc(writer *w, unsigned thumb)
{
	mov(w, 1, 0, AX, BX, CTX(r[15]));
	EMIT(0x83, thumb ? 0x4b : 0x63, CTX(cpsr), thumb ? XG_CPSR_T : 0xdf); /* or/and [rbx+cpsr],imm8 */
}

static void finish(writer *w, uint32_t kind, uint16_t insn)
{
	imm(w, AX, (kind << 16) | insn);
	EMIT(0x41,0x5c,0x5d,0x5b,0xc3); /* pop r12, rbp, rbx; ret */
}

static void patch(writer *w, unsigned at)
{
	unsigned delta = w->n - at - 4;
	for (unsigned i = 0; i < 4; ++i)
		w->p[at + i] = delta >> (8 * i);
}

static void memory(writer *w, const xi_op *o, const xi_insninfo *ii)
{
	/* (env, context, base + offset, value, descriptor) */
	if (o->src[1])
		EMIT(0x01,0xc8);
	else if (o->a.mem.offset) {
		byte(w, 0x05);
		word(w, o->a.mem.offset);
	}
	EMIT(0x48,0x89,0xd1, 0x89,0xc2, 0x48,0x89,0xde, 0x4c,0x89,0xe7, 0x41,0xb8);
	word(w, o->op | (o->a.mem.kind << 8) | (o->a.mem.flags << 16));
	call(w, (uintptr_t)access_guest);
	EMIT(0x41,0x83,0x7c,0x24,offsetof(xb_x64_env, exc),0, 0x0f,0x84);
	unsigned at = w->n;
	word(w, 0);
	imm(w, AX, ii->addr);
	pc(w, ii->thumb);
	finish(w, XB_X64_FAULT, o->insn);
	if (w->n <= w->cap)
		patch(w, at);
}

static void helper(writer *w, const xi_op *o)
{
	if (o->op == XI_VFP_VECTOR) {
		EMIT(0x48,0x89,0xdf); /* rdi = context */
		imm(w, SI, o->a.imm);
	} else {
		EMIT(0x48,0x89,0xc7, 0x48,0x89,0xce); /* rdi = A, rsi = B, rdx = C */
		load(w, CX, o->src[3]);
		mov(w, 1, 1, CX, BP, 0); /* temps[0] = aux */
		EMIT(0x48,0x89,0xe9);
	}
	EMIT(0x49,0x8b,0x44,0x24,offsetof(xb_x64_env, helpers), 0xff,0x90);
	word(w, 8 * (o->op == XI_VFP_VECTOR ? XI_HELPER_COUNT : o->a.imm));
	if (o->dst2)
		mov(w, 0, 0, DX, BP, 0);
	if (!o->width)
		EMIT(0x89,0xc0);
}

/* Bit i of each mask is the condition's answer for NZCV=i. Odd conditions invert. */
static void condition(writer *w, unsigned cond)
{
	static const uint16_t masks[] = {
		0xf0f0, 0xcccc, 0xff00, 0xaaaa, 0x0c0c, 0xaa55, 0x0a05, 0xffff
	};
	imm(w, CX, masks[cond / 2] ^ (cond & 1 ? 0xffff : 0));
	EMIT(0xc1,0xe8,28, 0x0f,0xa3,0xc1, 0x0f,0x92,0xc0); /* bt ecx,eax; setc al */
}

static int lower(writer *w, const xi_op *o, const xi_insninfo *ii)
{
	unsigned op = o->op, a = o->a.imm, wide = o->width;
	if (o->src[0])
		load(w, AX, o->src[0]);
	if (o->src[1])
		load(w, CX, o->src[1]);
	if (o->src[2])
		load(w, DX, o->src[2]);
	switch (op) {
	case XI_NOP: break;
	case XI_CONST:
		if (wide) {
			EMIT(0x48,0xb8);
			word(w, o->imm64);
			word(w, o->imm64 >> 32);
		} else
			imm(w, AX, a);
		break;
	case XI_GET: case XI_SET: case XI_GETS: case XI_SETS:
		slot(w, o);
		break;
	case XI_ADD: case XI_ADDF: case XI_ADC: case XI_ADCF:
	case XI_SUB: case XI_SUBF: case XI_SBC: case XI_SBCF: {
		int sub = op >= XI_SUB;
		int cin = op == XI_ADC || op == XI_ADCF || op == XI_SBC || op == XI_SBCF;
		if (cin) {
			EMIT(0x0f,0xba,0xe2,29); /* bt edx,29 */
			if (sub)
				byte(w, 0xf5); /* cmc */
		}
		if (wide)
			byte(w, 0x48);
		EMIT(sub ? (cin ? 0x19 : 0x29) : (cin ? 0x11 : 0x01),0xc8);
		if (o->dst2)
			arithmetic_flags(w, sub);
		break;
	}
	case XI_BIC: case XI_AND: case XI_ORR: case XI_EOR: case XI_NOT:
		if (op == XI_BIC)
			EMIT(0x48,0xf7,0xd1); /* not rcx */
		if (wide)
			byte(w, 0x48);
		if (op == XI_NOT)
			EMIT(0xf7,0xd0);
		else
			EMIT(op == XI_ORR ? 0x09 : op == XI_EOR ? 0x31 : 0x21,0xc8);
		break;
	case XI_LOGICF: logic_flags(w, o); break;
	case XI_SMULL: case XI_UMULL: case XI_MUL:
		if (op == XI_SMULL)
			EMIT(0x48,0x63,0xc0, 0x48,0x63,0xc9);
		if (op != XI_MUL)
			byte(w, 0x48);
		EMIT(0x0f,0xaf,0xc1);
		break;
	case XI_JOIN: EMIT(0x48,0xc1,0xe0,32, 0x48,0x09,0xc8); break;
	case XI_SPLIT_LO: EMIT(0x89,0xc0); break;
	case XI_SPLIT_HI: EMIT(0x48,0xc1,0xe8,32); break;
	case XI_LSL: case XI_LSR: case XI_ASR: case XI_ROR: shift(w, op); break;
	case XI_SHIFT_C:
		EMIT(0x89,0xc7, 0x89,0xce);
		imm(w, CX, a);
		call(w, (uintptr_t)carry);
		break;
	case XI_RRX: EMIT(0xd1,0xe9, 0xd1,0xd8); break; /* shr ecx,1; rcr eax,1 */
	case XI_CLZ:
		imm(w, CX, 63); /* bsr leaves dst undefined for zero */
		EMIT(0x0f,0xbd,0xc0, 0x0f,0x44,0xc1, 0x83,0xf0,31);
		break;
	case XI_REV: EMIT(0x0f,0xc8); break;
	case XI_REV16: EMIT(0x0f,0xc8, 0xc1,0xc8,16); break;
	case XI_REVSH: EMIT(0x66,0xc1,0xc8,8, 0x0f,0xbf,0xc0); break;
	case XI_SXTB: EMIT(0x0f,0xbe,0xc0); break;
	case XI_SXTH: EMIT(0x0f,0xbf,0xc0); break;
	case XI_UXTB: EMIT(0x0f,0xb6,0xc0); break;
	case XI_UXTH: EMIT(0x0f,0xb7,0xc0); break;
	case XI_CMPEQ: case XI_CMPULT:
		EMIT(0x39,0xc8, 0x0f,op == XI_CMPEQ ? 0x94 : 0x92,0xc0, 0x0f,0xb6,0xc0);
		break;
	case XI_SELECT: EMIT(0x85,0xc0, 0x48,0x0f,0x45,0xd1, 0x48,0x89,0xd0); break;
	case XI_CONDTEST:
		if (a > 14)
			return 0;
		condition(w, a);
		break;
	case XI_LOAD: case XI_STORE: case XI_LOADEX: case XI_STOREEX: case XI_SWAP:
		if (o->a.mem.kind > XI_MEM_U64)
			return 0;
		memory(w, o, ii);
		break;
	case XI_CLREX:
		imm(w, AX, 0);
		mov(w, 1, 0, AX, BX, CTX(excl_valid));
		break;
	case XI_BRANCH_IF: case XI_BRANCH_IFNOT:
		EMIT(0x85,0xc0, 0x0f,op == XI_BRANCH_IF ? 0x85 : 0x84);
		word(w, w->pending[a]);
		w->pending[a] = w->n - 4;
		break;
	case XI_LABEL:
		for (unsigned at = w->pending[a]; at;) {
			const uint8_t *p = w->p + at;
			unsigned next = p[0] | (p[1] << 8) | (p[2] << 16) | ((unsigned)p[3] << 24);
			patch(w, at);
			at = next;
		}
		break;
	case XI_EXIT: case XI_EXIT_IND:
		if (op == XI_EXIT_IND && o->a.exit.interwork == XI_IW_BIT0) {
			EMIT(0x89,0xc1, 0x83,0xe1,1, 0xc1,0xe1,5, 0x83,0xe0,0xfe);
			pc(w, 0);
			EMIT(0x09,0x4b,CTX(cpsr));
		} else {
			if (op == XI_EXIT)
				imm(w, AX, o->a.exit.target);
			else
				EMIT(0x83,0xe0,o->a.exit.thumb ? 0xfe : 0xfc);
			pc(w, o->a.exit.thumb);
		}
		finish(w, o->a.exit.kind, o->insn);
		break;
	case XI_SVC:
		imm(w, AX, ii->addr + ii->size);
		pc(w, ii->thumb);
		EMIT(0x4c,0x89,0xe7, 0x48,0x89,0xde);
		imm(w, DX, a);
		call(w, (uintptr_t)svc);
		break;
	case XI_HELPER: case XI_VFP_VECTOR:
		if (op == XI_HELPER) {
			if (a >= XI_HELPER_COUNT)
				return 0;
			for (unsigned i = 0; i < 3; ++i)
				if (!o->src[i])
					load(w, i, 0);
		}
		helper(w, o);
		break;
	case XI_FAULT:
		imm(w, AX, ii->addr);
		pc(w, ii->thumb);
		EMIT(0x41,0x89,0x44,0x24,offsetof(xb_x64_env, addr),
		     0x41,0xc7,0x44,0x24,offsetof(xb_x64_env, exc));
		word(w, a == XI_FAULT_BKPT ? XG_EXC_BKPT : XG_EXC_UNDEF);
		finish(w, XB_X64_FAULT, o->insn);
		break;
	default: return 0;
	}
	if (o->dst)
		mov(w, 1, 1, AX, BP, 8u * o->dst);
	if (o->dst2)
		mov(w, 1, 1, DX, BP, 8u * o->dst2);
	return 1;
}

xb_x64_status xb_x64_emit(const xi_block *b, uint8_t *code, uint32_t capacity, uint32_t *used)
{
	if (!used)
		return XB_X64_BAD;
	*used = 0;
	if (!code || !b || !b->ops || !b->insns || b->nops > b->maxops || b->ninsns > b->maxinsns ||
	    b->nlabels > 512 || xi_verify(b) != XI_OK)
		return XB_X64_BAD;
	writer state, *w = &state;
	w->p = code;
	w->n = 0;
	w->cap = capacity;
	for (unsigned i = 0; i < b->nlabels; ++i)
		w->pending[i] = 0;
	EMIT(0xf3,0x0f,0x1e,0xfa, 0x53,0x55,0x41,0x54, /* endbr64; push rbx, rbp, r12 */
	     0x48,0x89,0xfb, 0x48,0x89,0xf5, 0x49,0x89,0xd4);
	for (unsigned i = 0; i < b->nops; ++i) {
		const xi_op *o = &b->ops[i];
		if (!lower(w, o, &b->insns[o->insn]))
			return XB_X64_BAD;
		if (w->n > capacity)
			return XB_X64_FULL;
	}
	*used = w->n;
	return XB_X64_OK;
}
