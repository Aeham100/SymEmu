// SysV AMD64 exception traps. Save the return address separately because the
// caller reuses the stack after Trap returns.
#include <kernel/kern_priv.h>
#include "plat_priv.h"
static_assert(EXC_TRAP_CTX_SZ * 4 >= 64, "exception trap storage");
__asm__(R"(
.text
.global HostedTrapRestore
HostedTrapRestore:
	mov %edi,%edi
	mov 0(%rdi),%rbx
	mov 8(%rdi),%rbp
	mov 16(%rdi),%r12
	mov 24(%rdi),%r13
	mov 32(%rdi),%r14
	mov 40(%rdi),%r15
	mov 48(%rdi),%rsp
	mov %esi,%eax
	jmp *56(%rdi)

.global _ZN8TExcTrap4TrapEv
_ZN8TExcTrap4TrapEv:
	lea DefaultExcTrapHandler(%rip),%esi
.global _ZN8TExcTrap4TrapEPFvPS_P7DThreadPvE
_ZN8TExcTrap4TrapEPFvPS_P7DThreadPvE:
	lea HostedTrapFinish(%rip),%rax
	jmp 1f
.global _ZN11TIpcExcTrap4TrapEP7DThread
_ZN11TIpcExcTrap4TrapEP7DThread:
	lea HostedIpcTrapFinish(%rip),%rax
1:
	mov %edi,%edi
	mov %rbx,0(%rdi)
	mov %rbp,8(%rdi)
	mov %r12,16(%rdi)
	mov %r13,24(%rdi)
	mov %r14,32(%rdi)
	mov %r15,40(%rdi)
	lea 8(%rsp),%rdx
	mov %rdx,48(%rdi)
	mov (%rsp),%rdx
	mov %rdx,56(%rdi)
	jmp *%rax
)");
#include "../xlat_exc.h"
