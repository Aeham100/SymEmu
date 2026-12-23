#define hrt_ilp32_main hrt_a64_main
#include "../hrt_ilp32.h"

// the generic timer's virtual count and frequency (EL0 access enabled by Linux for the vDSO)
uint64_t hcounter(void) {
	uint64_t v;
	__asm__ volatile("isb\n mrs %0, cntvct_el0" : "=r"(v));
	return v;
}

uint32_t hcounter_freq(void) {
	uint64_t f;
	__asm__ volatile("mrs %0, cntfrq_el0" : "=r"(f));
	return (uint32_t)f;
}
