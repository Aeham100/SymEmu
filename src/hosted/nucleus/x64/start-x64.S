.text
.global _start
_start:
	xor %ebp,%ebp
	mov %rsp,%rbx
	lea __ehdr_start(%rip),%rdi
	lea _DYNAMIC(%rip),%rsi
	call nu_relocate
	mov %rbx,%rdi
	call nu_main
	ud2

.global nu_enter
nu_enter:
	mov %rdx,%rsp
	and $-16,%rsp
	mov %rdi,%rax
	mov %esi,%edi
	xor %ebp,%ebp
	jmp *%rax

.global nu_clone_raw
nu_clone_raw:
	mov 8(%rsp),%rax
	sub $16,%rsi
	mov %r9,(%rsi)
	mov %rax,8(%rsi)
	mov %r8,%r10
	mov %rcx,%r8
	mov $56,%eax
	syscall
	test %rax,%rax
	jnz 1f
	pop %rax
	pop %rdi
	xor %ebp,%ebp
	call *%rax
	mov %eax,%edi
	mov $60,%eax
	syscall
	ud2
1:	ret

.global nu_sig_restorer
nu_sig_restorer:
	mov $15,%eax
	syscall
	ud2
.section .note.GNU-stack,"",@progbits
