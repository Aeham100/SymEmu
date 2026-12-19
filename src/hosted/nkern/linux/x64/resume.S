// All host code uses -mno-red-zone and -mgeneral-regs-only. Preserve flags and
// every interrupted register. Align the stack even when interrupted in a prologue.
.text
.global DivertHook
DivertHook:
	pushq $0
	pushfq
	push %rax
	push %rcx
	push %rdx
	push %rsi
	push %rdi
	push %r8
	push %r9
	push %r10
	push %r11
	push %rbp
	mov %rsp,%rbp
	and $-16,%rsp
	call NThread__DivertPc
	mov %rax,88(%rbp)
	call NThread__Diverted
	mov %rbp,%rsp
	pop %rbp
	pop %r11
	pop %r10
	pop %r9
	pop %r8
	pop %rdi
	pop %rsi
	pop %rdx
	pop %rcx
	pop %rax
	popfq
	ret

.global HostedExcTrampoline
HostedExcTrampoline:
	// RDI = RSP = TWin32ExcInfo. Return PC goes in the gap below the original RSP.
	call NThread__HostedHandleException
	mov 280(%rsp),%rdx
	mov 288(%rsp),%rax
	mov %rax,-8(%rdx)
	lea -8(%rdx),%rax
	mov %rax,152(%rsp)
	pushq 296(%rsp)
	popfq
	lea 32(%rsp),%rsp
	pop %r8
	pop %r9
	pop %r10
	pop %r11
	pop %r12
	pop %r13
	pop %r14
	pop %r15
	pop %rdi
	pop %rsi
	pop %rbp
	pop %rbx
	pop %rdx
	pop %rax
	pop %rcx
	pop %rsp
	ret

.globl HostedCopyBytes, HostedCopyInsn, HostedCopyFailed
.type HostedCopyBytes,@function
HostedCopyBytes:
	mov %edi,%edi
	mov %esi,%esi
	mov %edx,%ecx
	xor %eax,%eax
HostedCopyInsn:
	rep movsb
	ret
HostedCopyFailed:
	mov $-1,%eax
	ret
.size HostedCopyBytes, .-HostedCopyBytes
.section .note.GNU-stack,"",@progbits
