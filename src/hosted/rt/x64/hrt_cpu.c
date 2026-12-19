#include "../hrt_ilp32.h"

// Divide the invariant TSC by eight to fit hcounter_freq's range. CPUID.15
// supplies the crystal ratio. Calibrate against CLOCK_MONOTONIC if it omits Hz.
static uint32_t freq;
static uint64_t ticks(void) {
	uint32_t lo, hi;
	__asm__ volatile("lfence; rdtsc" : "=a"(lo), "=d"(hi) :: "memory");
	return ((uint64_t)hi << 29) | (lo >> 3);
}
uint64_t hcounter(void) {
	return freq ? ticks() : hnow_ns_syscall();
}
uint32_t hcounter_freq(void) {
	if (freq) return freq;
	uint32_t a, b, c, d;
#define CPUINFO(leaf) __asm__ volatile("cpuid" : "=a"(a), "=b"(b), "=c"(c), "=d"(d) : "a"(leaf), "c"(0))
	CPUINFO(0x80000000);
	if (a < 0x80000007) return 1000000000;
	CPUINFO(0x80000007);
	if (!(d & 256)) return 1000000000;
	CPUINFO(0);
	if (a >= 0x15) {
		CPUINFO(0x15);
		if (a && b && c) freq = (uint32_t)((uint64_t)c * b / a / 8);
	}
	if (!freq) {
		uint64_t ns = hnow_ns_syscall(), t = ticks();
		hsleep_us(10000);
		uint64_t elapsed = ticks() - t, duration = hnow_ns_syscall() - ns;
		if (duration) freq = (uint32_t)(elapsed * 1000000000ull / duration);
	}
	return freq ? freq : 1000000000;
}
