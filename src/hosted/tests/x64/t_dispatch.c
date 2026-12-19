// Exercise LP64 -> x32 -> JIT -> x32 crossings, code replacement and guest faults.
#include "hrt.h"
#include "../../guest/guest.h"
#include "../../nucleus/nu.h"

enum { Code = 0x80000000u, Data = 0x40000000u };
static int depth;
static uint32_t second_page, code_rights = XG_PAGE_EXEC | XG_PAGE_READ;
static void lock(void) { ++depth; }
static void unlock(void) { --depth; }
static uint32_t query(uint32_t a) {
	if (!depth) return 0;
	if (a - Code < 5 * 4096) return code_rights;
	if (a - Data < 4096) return XG_PAGE_READ | XG_PAGE_WRITE;
	if (a - (Data + 4096) < 4096) return second_page;
	return 0;
}
static void svc(xg_context *c, uint32_t n) {
	HCHECK(n == 42 && c->r[15] == Code + 12 && depth == 0, "svc with next PC and unlocked kernel");
	c->r[0] += n;
}
#define CALL(name,a,b) nu_call7(t->xlat_##name,t->ctx,(uint32_t)(a),(b),0,0,0,0)
int main(int argc, char **argv) {
	const struct nu_table *t = hrt_nucleus;
	uint32_t k[] = { (uint32_t)svc, (uint32_t)query, (uint32_t)lock, (uint32_t)unlock };
	uint32_t *p = hmmap((void *)Code, 5 * 4096, 3, MAP_PRIVATE|MAP_ANONYMOUS|MAP_FIXED_NOREPLACE, -1, 0);
	uint32_t *d = hmmap((void *)Data, 8192, 3, MAP_PRIVATE|MAP_ANONYMOUS|MAP_FIXED_NOREPLACE, -1, 0);
	if ((uint32_t)p != Code || (uint32_t)d != Data || CALL(init,k,4)) return 1;
	xg_context c = {0};
	c.r[1] = Data;
	c.r[2] = Code + 33;
	c.r[15] = Code;
	c.cpsr = XG_CPSR_USER;
	uint32_t h = CALL(thread,&c,0);
	p[0] = 0xe3a00007; // mov r0,#7
	p[1] = 0xe5810000; // str r0,[r1]
	p[2] = 0xef00002a; // svc #42
	p[3] = 0xe12fff12; // bx r2
	p[8] = 0xbe003001; // Thumb adds r0,#1; bkpt
	HCHECK(CALL(stop,h,0) == 0 && CALL(run,h,0) == NU_XLAT_STOP && c.r[15] == Code, "stop before entry");
	for (unsigned i = 0; i < 3; ++i) {
		c.r[15] = Code;
		c.cpsr = XG_CPSR_USER;
		p[0] = i == 2 ? 0xe3a00009 : 0xe3a00007;
		uint64_t r = CALL(run,h,0);
		HCHECK((uint32_t)r == (NU_XLAT_FAULT | XG_EXC_BKPT << 8) && r >> 32 == Code + 34 &&
		       (c.cpsr & XG_CPSR_T) && *d == (i == 2 ? 9u : 7u) && c.r[0] == *d + 43,
		       "ARM -> Thumb, run %u, r0=%u fault=%llx", i, c.r[0], r);
	}
	c.r[15] = Code;
	c.cpsr = XG_CPSR_USER;
	c.r[1] = t->image_lo;
	uint64_t r = CALL(run,h,0);
	HCHECK((uint32_t)r == (NU_XLAT_FAULT | XG_EXC_DATA << 8) && r >> 32 == t->image_lo &&
	       c.r[15] == Code + 4, "kernel address rejected at store");
	struct nu_xlat_stats stats;
	HCHECK(CALL(stats,&stats,0) == 0 && stats.counter_hz && stats.lookups > stats.translations &&
	       stats.svc_exits == 3 && stats.guest_faults == 4, "cached execution and dispatcher counters");
	// These Thumb PCs hash to the same set. Force eviction, then revisit the first.
	for (unsigned i = 0; i < 6; ++i) {
		unsigned index = i % 5;
		uint32_t pc = Code + 128 + index * 4098;
		uint32_t pair = 0xbe002000u | index;
		__builtin_memcpy((void *)pc, &pair, sizeof pair); // Thumb movs r0,#index; bkpt
		c.cpsr = XG_CPSR_USER | XG_CPSR_T;
		c.r[15] = pc;
		r = CALL(run,h,0);
		HCHECK((uint32_t)r == (NU_XLAT_FAULT | XG_EXC_BKPT << 8) && c.r[0] == index,
		       "cache collision %u", i);
	}
	HCHECK(CALL(stats,&stats,0) == 0 && stats.drops >= 3 && stats.selfcheck_fails == 1,
	       "replacement and code changes accounted for");
	// Keep both host pages mapped. Reuse the same translated store as guest rights change.
	p[0] = 0xe5810000; // str r0,[r1]
	p[1] = 0xe1200070; // bkpt
	c.cpsr = XG_CPSR_USER;
	c.r[1] = Data + 4094;
	c.r[0] = 0x12345678;
	d[1023] = d[1024] = 0;
	c.r[15] = Code;
	r = CALL(run,h,0);
	HCHECK((uint32_t)r == (NU_XLAT_FAULT | XG_EXC_DATA << 8) && r >> 32 == Data + 4096 &&
	       c.r[15] == Code && !d[1023] && !d[1024], "reserved second page prevents partial store");
	second_page = XG_PAGE_READ | XG_PAGE_WRITE;
	c.r[15] = Code;
	r = CALL(run,h,0);
	HCHECK((uint32_t)r == (NU_XLAT_FAULT | XG_EXC_BKPT << 8) &&
	       d[1023] == 0x56780000 && d[1024] == 0x1234, "granting write permits a cross-page store");
	second_page = XG_PAGE_READ;
	c.r[0] = 0;
	c.r[15] = Code;
	r = CALL(run,h,0);
	HCHECK((uint32_t)r == (NU_XLAT_FAULT | XG_EXC_DATA << 8) && c.r[15] == Code &&
	       d[1023] == 0x56780000 && d[1024] == 0x1234, "revoking write protects both halves");
	p[0] = 0xe5910000; // ldr r0,[r1]
	c.r[15] = Code;
	r = CALL(run,h,0);
	HCHECK((uint32_t)r == (NU_XLAT_FAULT | XG_EXC_BKPT << 8) && c.r[0] == 0x12345678,
	       "read-only second page permits a cross-page load");
	second_page = 0;
	c.r[0] = 0;
	c.r[15] = Code;
	r = CALL(run,h,0);
	HCHECK((uint32_t)r == (NU_XLAT_FAULT | XG_EXC_DATA << 8) && r >> 32 == Data + 4096 &&
	       c.r[15] == Code && !c.r[0], "revoked read leaves destination unchanged");
	code_rights = XG_PAGE_READ;
	c.r[15] = Code;
	r = CALL(run,h,0);
	HCHECK((uint32_t)r == (NU_XLAT_FAULT | XG_EXC_PREFETCH << 8) && r >> 32 == Code &&
	       c.r[15] == Code, "revoking execute blocks a cached translation");
	HCHECK(!depth && CALL(thread_free,h,0) == 0, "balanced locks, thread released");
	return htest_done();
}
