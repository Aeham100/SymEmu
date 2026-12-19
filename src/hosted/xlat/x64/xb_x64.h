/* Plain AMD64 back end. SysV LP64. Buffers and executable permissions belong to the caller. */
#ifndef XB_X64_H
#define XB_X64_H
#include "xi.h"
#include "guest.h"

typedef struct xb_x64_env {
	void *user;
	/* Return zero on success. Little endian, sizes 1, 2, 4. */
	int (*read)(void *, uint32_t addr, uint32_t size, uint32_t *value);
	int (*write)(void *, uint32_t addr, uint32_t size, uint32_t value);
	void (*svc)(void *, xg_context *, uint32_t number);
	/* xi_helper order, followed by the vector helper. Same signatures as xb_a64_helpers. */
	const void *const *helpers;
	/* Atomic compare/exchange or unconditional exchange. Updates *old with observed value.
	 * Nonzero return means data abort. Required for SWP and STREX. */
	int (*exchange)(void *, uint32_t addr, uint32_t size, uint64_t *old, uint64_t value, int compare);
	uint32_t exc, addr; /* fault only */
} xb_x64_env;

/* Low 16 bits: instruction index. High 16: exit kind or XB_X64_FAULT.
 * Provide b->ntemps + 1 scratch words. The block retains no pointers into the IR. */
#define XB_X64_FAULT 0xffffu
typedef uint32_t (*xb_x64_fn)(xg_context *, uint64_t *temps, xb_x64_env *);
typedef enum { XB_X64_OK, XB_X64_FULL, XB_X64_BAD } xb_x64_status;
xb_x64_status xb_x64_emit(const xi_block *b, uint8_t *code, uint32_t capacity, uint32_t *used);
#endif
