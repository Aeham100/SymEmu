// Hosted EKA2 kernel platform, arm64 (ILP32): the exception trap's register save/restore and the entry into user code.
// The a64 twins of kernel/linux/arm/kplat_cpu.cpp (hosted-arm64 P1). Original work for qembian.
#include <kernel/kern_priv.h>
#include "plat_priv.h"

extern "C" {
void DefaultExcTrapHandler(TExcTrap* xt, DThread*, TAny*);
TInt HostedTrapFinish(TExcTrap* aTrap, TExcTrapHandler aHandler);
TInt HostedIpcTrapFinish(TIpcExcTrap* aTrap, DThread* aClient);
}

// A TExcTrap is a setjmp: Trap() saves x19-x28, x29, x30 and sp into iState (offset 0, 26 words: EXC_TRAP_CTX_SZ) and
// returns 0; HostedTrapRestore(trap, r) restores them and "returns from Trap()" with r. GCC ignores `naked` on aarch64,
// so the three Trap functions are assembler under their C++ names (Itanium mangling, the same as the ARM build's).
// iState may be only 4-aligned (an ILP32 class of TInts and pointers): stp/ldp to normal memory allow that.
static_assert(EXC_TRAP_CTX_SZ * 4 >= 13 * 8, "TExcTrap iState holds x19-x30 and sp");
__asm__(
	".text\n .balign 4\n"
	".global HostedTrapRestore\n .type HostedTrapRestore, %function\n HostedTrapRestore:\n"
	"	mov	w0, w0\n"
	"	ldp	x19, x20, [x0, #0]\n	ldp	x21, x22, [x0, #16]\n	ldp	x23, x24, [x0, #32]\n"
	"	ldp	x25, x26, [x0, #48]\n	ldp	x27, x28, [x0, #64]\n	ldp	x29, x30, [x0, #80]\n"
	"	ldr	x9, [x0, #96]\n"
	"	mov	sp, x9\n"
	"	mov	w0, w1\n"
	"	ret\n"
	"HostedTrapSave:\n"						// x0 = the trap (zero-extended): save, keep x0, x30
	"	stp	x19, x20, [x0, #0]\n	stp	x21, x22, [x0, #16]\n	stp	x23, x24, [x0, #32]\n"
	"	stp	x25, x26, [x0, #48]\n	stp	x27, x28, [x0, #64]\n	stp	x29, x30, [x0, #80]\n"
	"	mov	x9, sp\n"
	"	str	x9, [x0, #96]\n"
	"	ret	x10\n"
	// TExcTrap::Trap()
	".global _ZN8TExcTrap4TrapEv\n .type _ZN8TExcTrap4TrapEv, %function\n _ZN8TExcTrap4TrapEv:\n"
	"	mov	w0, w0\n"
	"	adr	x10, 1f\n"
	"	b	HostedTrapSave\n"
	"1:	adrp	x1, DefaultExcTrapHandler\n"
	"	add	x1, x1, :lo12:DefaultExcTrapHandler\n"
	"	b	HostedTrapFinish\n"
	// TExcTrap::Trap(TExcTrapHandler)
	".global _ZN8TExcTrap4TrapEPFvPS_P7DThreadPvE\n .type _ZN8TExcTrap4TrapEPFvPS_P7DThreadPvE, %function\n"
	"_ZN8TExcTrap4TrapEPFvPS_P7DThreadPvE:\n"
	"	mov	w0, w0\n"
	"	adr	x10, 2f\n"
	"	b	HostedTrapSave\n"
	"2:	b	HostedTrapFinish\n"
	// TIpcExcTrap::Trap(DThread*)
	".global _ZN11TIpcExcTrap4TrapEP7DThread\n .type _ZN11TIpcExcTrap4TrapEP7DThread, %function\n"
	"_ZN11TIpcExcTrap4TrapEP7DThread:\n"
	"	mov	w0, w0\n"
	"	adr	x10, 3f\n"
	"	b	HostedTrapSave\n"
	"3:	b	HostedIpcTrapFinish\n");

#include "../xlat_exc.h"
