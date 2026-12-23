/* Plain AMD64 dispatcher. One private W^X block cache per guest thread.
 * A slot is reused only after the previous block returned. Guest bytes are checked
 * on every hit, including ROM, so process switches need no invalidation list. */
#include "nu.h"
#include "nu_xlat.h"
#include "nu_sys.h"
#include "xb_x64.h"
#include "xb_a64.h" /* portable C adapter table only */

enum { Threads = 1024, Sets = 2048, Ways = 4, Slots = Sets * Ways, SlotSize = 32768, MaxOps = 1024, MaxInsns = 16 };
struct block {
	uint32_t pc, len, thumb, used;
	uint8_t bytes[4 * MaxInsns];
};
struct thread {
	xg_context *guest;
	uint32_t stop;
	uint8_t victim[Sets];
	struct block blocks[Slots];
	xi_op ops[MaxOps];
	xi_insninfo insns[MaxInsns];
	uint64_t temps[4096];
	uint8_t code[Slots][SlotSize] __attribute__((aligned(4096)));
};

static struct thread *threads[Threads];
static void (*exec_call)(xg_context *, uint32_t);
static uint32_t (*query)(uint32_t);
static void (*lock)(void), (*unlock)(void);
static uint8_t *view;
static struct nu_xlat_stats stats = { .counter_hz = 1000000000 };

static void raise_max(uint64_t *field, uint64_t value)
{
	uint64_t max = __atomic_load_n(field, __ATOMIC_RELAXED);
	while (max < value && !__atomic_compare_exchange_n(field, &max, value, 0,
	       __ATOMIC_RELAXED, __ATOMIC_RELAXED)) {}
}

static uint64_t now_ns(void)
{
	uint64_t ts[2];
	if (nu_sys(NU_SYS_clock_gettime, 1, ts, 0, 0, 0, 0))
		return 0;
	return ts[0] * 1000000000 + ts[1];
}

#define COUNT(field,n) __atomic_fetch_add(&stats.field, (n), __ATOMIC_RELAXED)

static struct thread *lookup(uint64_t h)
{
	return h && h <= Threads ? __atomic_load_n(&threads[h-1], __ATOMIC_ACQUIRE) : 0;
}

int64_t nu_xlat_init(uint64_t ctx, uint64_t funcs, uint64_t n, uint64_t flags)
{
	(void)ctx; (void)flags;
	if (query || !funcs || n < 4 || funcs > NU_LOW_TOP - 16 || !nu_guest_base())
		return NU_EINVAL;
	const uint32_t *k = (const uint32_t *)funcs;
	view = (uint8_t *)nu_guest_base();
	exec_call = (void *)(uintptr_t)k[0];
	query = (void *)(uintptr_t)k[1];
	lock = (void *)(uintptr_t)k[2];
	unlock = (void *)(uintptr_t)k[3];
	return 0;
}

int64_t nu_xlat_thread(uint64_t ctx, uint64_t guest)
{
	(void)ctx;
	if (!query || !guest || guest > NU_LOW_TOP - sizeof(xg_context))
		return NU_EINVAL;
	int64_t r = nu_sys(NU_SYS_mmap, 0, sizeof(struct thread), NU_PROT_READ | NU_PROT_WRITE,
	                   NU_MAP_PRIVATE | NU_MAP_ANONYMOUS, -1, 0);
	if (r < 0)
		return r;
	struct thread *t = (struct thread *)r;
	/* Keep adjacent slots at the same protection between emissions, so the
	 * host can merge their VMAs even when the cache is partly populated. */
	if (nu_sys(NU_SYS_mprotect, t->code, sizeof t->code, NU_PROT_READ | NU_PROT_EXEC, 0, 0, 0)) {
		nu_sys(NU_SYS_munmap, t, sizeof *t, 0, 0, 0, 0);
		return NU_EFAULT;
	}
	t->guest = (xg_context *)guest;
	for (unsigned i = 0; i < Threads; i++) {
		struct thread *empty = 0;
		if (__atomic_compare_exchange_n(&threads[i], &empty, t, 0, __ATOMIC_RELEASE, __ATOMIC_RELAXED))
			return i + 1;
	}
	nu_sys(NU_SYS_munmap, t, sizeof *t, 0, 0, 0, 0);
	return NU_ENOMEM;
}

/* Scheduler locked from permission lookup through access. No direct low kernel pointers. */
static int allowed(uint32_t a, uint32_t n, uint32_t right)
{
	if (a >= 0xc0000000u || n > 0xc0000000u - a || !(query(a) & right))
		return 0;
	return (a & 4095) + n <= 4096 || (query(a + n - 1) & right);
}

static int read_guest(void *u, uint32_t a, uint32_t n, uint32_t *v)
{
	(void)u;
	lock();
	int ok = allowed(a, n, XG_PAGE_READ);
	if (ok) {
		*v = 0;
		__builtin_memcpy(v, view + a, n);
	}
	unlock();
	return !ok;
}

static int write_guest(void *u, uint32_t a, uint32_t n, uint32_t v)
{
	(void)u;
	lock();
	int ok = allowed(a, n, XG_PAGE_WRITE);
	if (ok)
		__builtin_memcpy(view + a, &v, n);
	unlock();
	return !ok;
}

static int exchange(void *u, uint32_t a, uint32_t n, uint64_t *old, uint64_t val, int compare)
{
	(void)u;
	lock();
	int ok = !(a & (n - 1)) && allowed(a, n, XG_PAGE_READ) && allowed(a, n, XG_PAGE_WRITE);
	if (ok) {
#define EXCHANGE(type) do { \
		type *p = (type *)(view + a), expected = (type)*old; \
		if (compare) __atomic_compare_exchange_n(p, &expected, (type)val, 0, __ATOMIC_SEQ_CST, __ATOMIC_SEQ_CST); \
		else expected = __atomic_exchange_n(p, (type)val, __ATOMIC_SEQ_CST); \
		*old = expected; \
	} while (0)
		switch (n) {
		case 1: EXCHANGE(uint8_t); break;
		case 2: EXCHANGE(uint16_t); break;
		case 4: EXCHANGE(uint32_t); break;
		case 8: EXCHANGE(uint64_t); break;
		default: ok = 0;
		}
#undef EXCHANGE
	}
	unlock();
	return !ok;
}

static void svc(void *u, xg_context *c, uint32_t number)
{
	(void)u;
	COUNT(svc_exits, 1);
	exec_call(c, number);
}

static int64_t fault(uint32_t exc, uint32_t a)
{
	COUNT(guest_faults, 1);
	return (int64_t)((uint64_t)a << 32 | exc << 8 | NU_XLAT_FAULT);
}

int64_t nu_xlat_run(uint64_t ctx, uint64_t handle)
{
	(void)ctx;
	struct thread *t = lookup(handle);
	if (!t)
		return NU_EINVAL;
	xg_context *c = t->guest;
	xb_x64_env env = { t, read_guest, write_guest, svc, xb_a64_helpers, exchange, 0, 0 };
	for (;;) {
		if (__atomic_exchange_n(&t->stop, 0, __ATOMIC_ACQUIRE)) {
			COUNT(stops, 1);
			return NU_XLAT_STOP;
		}
		uint32_t pc = c->r[15], th = !!(c->cpsr & XG_CPSR_T);
		if (pc & (th ? 1 : 3))
			return fault(XG_EXC_ALIGN, pc);
		COUNT(passes, 1);
		unsigned set = (pc >> 1 ^ pc >> 12 ^ pc >> 23 ^ th) % Sets;
		unsigned i = set * Ways;
		while (i < (set + 1) * Ways && t->blocks[i].len &&
		       (t->blocks[i].pc != pc || t->blocks[i].thumb != th))
			++i;
		if (i == (set + 1) * Ways)
			i = set * Ways + t->victim[set]++ % Ways;
		struct block *slot = &t->blocks[i];
		uint8_t *code = t->code[i];
		uint8_t bytes[4 * MaxInsns];
		unsigned n = sizeof bytes, left = 4096 - (pc & 4095);
		lock();
		if (!allowed(pc, 1, XG_PAGE_EXEC)) {
			unlock();
			return fault(XG_EXC_PREFETCH, pc);
		}
		if (n > left && !allowed(pc + left, 1, XG_PAGE_EXEC))
			n = left;
		__builtin_memcpy(bytes, view + pc, n);
		unlock();
		COUNT(lookups, 1);
		if (!slot->len || slot->pc != pc || slot->thumb != th || slot->len > n ||
		    __builtin_memcmp(bytes, slot->bytes, slot->len)) {
			COUNT(lookup_misses, 1);
			uint64_t start = now_ns();
			xi_block b;
			xi_init(&b, pc, th, t->ops, MaxOps, t->insns, MaxInsns);
			xi_lift_limits lim = { MaxInsns, 0, 0, 0 };
			xi_status s = xi_lift_block(bytes, n, pc, th, &lim, &b);
			if (s == XI_NEED_MORE)
				return fault(XG_EXC_PREFETCH, pc + n);
			if (s == XI_UNSUPPORTED)
				return fault(XG_EXC_UNDEF, pc);
			if (s != XI_OK || b.main_end <= pc || b.main_end - pc > n)
				return NU_EINVAL;
			if (slot->len) {
				if (slot->pc == pc && slot->thumb == th) COUNT(selfcheck_fails, 1);
				COUNT(drops, 1);
				COUNT(live_blocks, -1);
				COUNT(cache_used, -(uint64_t)slot->used);
				slot->len = 0;
			}
			if (nu_sys(NU_SYS_mprotect, code, SlotSize, NU_PROT_READ | NU_PROT_WRITE, 0, 0, 0))
				return NU_EFAULT;
			uint32_t used;
			if (xb_x64_emit(&b, code, SlotSize, &used) != XB_X64_OK)
				return NU_EINVAL;
			if (nu_sys(NU_SYS_mprotect, code, SlotSize, NU_PROT_READ | NU_PROT_EXEC, 0, 0, 0))
				return NU_EFAULT;
			slot->pc = pc;
			slot->thumb = th;
			slot->len = b.main_end - pc;
			__builtin_memcpy(slot->bytes, bytes, slot->len);
			uint64_t elapsed = now_ns() - start;
			COUNT(translate_ticks, elapsed);
			raise_max(&stats.translate_max_ticks, elapsed);
			slot->used = used;
			COUNT(live_blocks, 1);
			raise_max(&stats.cache_high, COUNT(cache_used, used) + used);
			COUNT(translations, 1);
			COUNT(host_bytes, used);
			COUNT(guest_bytes, slot->len);
		}
		uint32_t end = ((xb_x64_fn)code)(c, t->temps, &env);
		if (end >> 16 == XB_X64_FAULT)
			return fault(env.exc, env.addr);
	}
}

int64_t nu_xlat_stop(uint64_t ctx, uint64_t handle)
{
	(void)ctx;
	struct thread *t = lookup(handle);
	if (!t) return NU_EINVAL;
	__atomic_store_n(&t->stop, 1, __ATOMIC_RELEASE);
	return 0;
}

int64_t nu_xlat_thread_free(uint64_t ctx, uint64_t h)
{
	(void)ctx;
	if (!h || h > Threads) return NU_EINVAL;
	struct thread *t = __atomic_exchange_n(&threads[h-1], 0, __ATOMIC_ACQ_REL);
	if (!t) return NU_EINVAL;
	for (unsigned i = 0; i < Slots; ++i) {
		if (!t->blocks[i].len) continue;
		COUNT(live_blocks, -1);
		COUNT(cache_used, -(uint64_t)t->blocks[i].used);
	}
	return nu_sys(NU_SYS_munmap, t, sizeof *t, 0, 0, 0, 0);
}

int64_t nu_xlat_stats(uint64_t ctx, uint64_t out)
{
	(void)ctx;
	if (!out || out > NU_LOW_TOP - sizeof stats) return NU_EINVAL;
	*(struct nu_xlat_stats *)out = stats;
	return 0;
}

/* Checked memory callbacks report guest faults synchronously. Code is self-checked and private. */
int64_t nu_xlat_signal(uint64_t c, uint64_t s, uint64_t a, uint64_t u, uint64_t h)
{ (void)c; (void)s; (void)a; (void)u; (void)h; return 0; }
int64_t nu_xlat_invalidate(uint64_t c, uint64_t a, uint64_t n)
{ (void)c; (void)a; (void)n; return 0; }
int64_t nu_xlat_flush(uint64_t c) { (void)c; return 0; }
void nu_xlat_store_dir(const char *p, uint64_t m, uint32_t s) { (void)p; (void)m; (void)s; }
