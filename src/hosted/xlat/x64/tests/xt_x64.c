/* Alternate executor for tests/xt_eval.c. The oracle executable links no JIT and
 * this one links no evaluator. */
#include <sys/mman.h>
#include <stdlib.h>
#include <string.h>
#include "xe.h"
#include "xb_x64.h"
#include "xb_a64.h" /* portable table of C helper adapters */

/* The test harness owns the entire address space and is single threaded. */
static int exchange(void *user, uint32_t addr, uint32_t size, uint64_t *old, uint64_t val, int compare)
{
	const xe_env *env = user;
	uint32_t lo, hi = 0, n = size > 4 ? 4 : size;
	if (env->read(env->user, addr, n, &lo) || (size == 8 && env->read(env->user, addr + 4, 4, &hi)))
		return 1;
	uint64_t want = *old;
	*old = lo | ((uint64_t)hi << 32);
	if (compare && *old != want)
		return 0;
	return env->write(env->user, addr, n, (uint32_t)val) ||
	       (size == 8 && env->write(env->user, addr + 4, 4, val >> 32));
}

/* Test callbacks ignore user. */
xe_status xe_run(const xi_block *b, xg_context *ctx, const xe_env *env, uint64_t *temps, uint32_t count,
                 xe_result *out)
{
	static uint8_t *code;
	enum { CAP = 512 * 1024 };
	if (count <= b->ntemps)
		abort();
	if (!code)
		code = mmap(NULL, CAP, PROT_READ | PROT_WRITE, MAP_PRIVATE | MAP_ANONYMOUS, -1, 0);
	if (code == MAP_FAILED || mprotect(code, CAP, PROT_READ | PROT_WRITE))
		abort();
	uint32_t n;
	if (xb_x64_emit(b, code, CAP, &n) != XB_X64_OK || !n)
		abort();
	/* No partial block or write beyond the caller's arena on exhaustion. */
	if (n >= CAP)
		abort();
	uint32_t used;
	code[n - 1] = 0xa5;
	if (xb_x64_emit(b, code, n - 1, &used) != XB_X64_FULL || used || code[n - 1] != 0xa5)
		abort();
	if (xb_x64_emit(b, code, n, &used) != XB_X64_OK || used != n ||
	    mprotect(code, CAP, PROT_READ | PROT_EXEC))
		abort();
	xb_x64_env host = { (void *)env, env->read, env->write, env->svc, xb_a64_helpers, exchange, 0, 0 };
	uint32_t end = ((xb_x64_fn)code)(ctx, temps, &host);
	out->insn = end & 0xffff;
	out->exit_kind = end >> 16;
	out->end = out->exit_kind == XB_X64_FAULT ? XE_FAULT : XE_EXIT;
	out->exc = host.exc;
	out->addr = host.addr;
	return XE_OK;
}
