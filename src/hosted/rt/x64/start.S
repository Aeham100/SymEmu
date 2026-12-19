.text
.global _start
_start:
	call hrt_ilp32_main
	mov %eax,%edi
	call hexit
	ud2

// SysV clone(flags,stack,ptid,tls,ctid,fn,arg). Linux expects ctid before tls.
.global hclone_raw
hclone_raw:
	mov %edi,%edi
	and $-16,%esi
	mov %edx,%edx
	mov %r8d,%r10d
	mov %ecx,%r8d
	mov 8(%rsp),%eax
	sub $16,%esi
	mov %r9d,(%rsi)
	mov %eax,8(%rsi)
	mov $56,%eax
	syscall
	test %rax,%rax
	jnz 1f
	mov (%rsp),%eax
	mov 8(%rsp),%edi
	add $16,%rsp
	xor %ebp,%ebp
	call *%rax
	mov %eax,%edi
	mov $60,%eax
	syscall
	ud2
1:	ret

.global hrt_restorer
hrt_restorer:
	mov $15,%eax
	syscall
	ud2

// nu_call7(fn,a,b,c,d,e,f,g) -> fn(a,b,c,d,e,f,g), all arguments uint64_t.
// Slide the two stack arguments down one slot and tail-call on the original return address.
.global nu_call7
nu_call7:
	mov %rdi,%rax
	mov %rsi,%rdi
	mov %rdx,%rsi
	mov %rcx,%rdx
	mov %r8,%rcx
	mov %r9,%r8
	mov 8(%rsp),%r9
	mov 16(%rsp),%r10
	mov %r10,8(%rsp)
	jmp *%rax
.section .note.GNU-stack,"",@progbits
