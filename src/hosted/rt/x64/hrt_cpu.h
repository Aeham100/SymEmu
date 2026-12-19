// 32-bit pointers in the image, 64-bit structures at the Linux boundary.
#pragma once
#include "syscall.h"
#define HRT_CPU_X64 1
typedef unsigned int size_t;
typedef int ptrdiff_t;
#ifndef NULL
#define NULL 0
#endif
enum {
	SYS_ioctl = 16, SYS_ftruncate = 77, SYS_openat = 257, SYS_close = 3, SYS_lseek = 8, SYS_read = 0,
	SYS_write = 1, SYS_pread64 = 17, SYS_exit = 60, SYS_exit_group = 231, SYS_waitid = 247, SYS_futex = 202,
	SYS_nanosleep = 35, SYS_clock_gettime = 228, SYS_sched_setaffinity = 203, SYS_sched_getaffinity = 204,
	SYS_sched_yield = 24, SYS_kill = 62, SYS_tgkill = 234, SYS_sigaltstack = 131, SYS_rt_sigaction = 13,
	SYS_rt_sigprocmask = 14, SYS_rt_sigreturn = 15, SYS_prctl = 157, SYS_getpid = 39, SYS_gettid = 186,
	SYS_munmap = 11, SYS_clone = 56, SYS_mmap = 9, SYS_mprotect = 10, SYS_wait4 = 61,
	SYS_process_vm_readv = 310, SYS_process_vm_writev = 311, SYS_seccomp = 317, SYS_memfd_create = 319,
	SYS_mknodat = 259, SYS_mkdirat = 258, SYS_unlinkat = 263, SYS_renameat = 264, SYS_renameat2 = 316, SYS_fallocate = 285, SYS_pwrite64 = 18,
	SYS_socketpair = 53, SYS_recvfrom = 45, SYS_madvise = 28,
	SYS_execve = 59, SYS_socket = 41, SYS_bind = 49, SYS_listen = 50, SYS_connect = 42, SYS_sendto = 44,
	SYS_setsockopt = 54, SYS_shutdown = 48, SYS_accept4 = 288,
};

#define hsys64 x64_sys
static inline long hsys6(long n, long a, long b, long c, long d, long e, long f)
{
	return (long)x64_sys(n, (uint32_t)a, (uint32_t)b, (uint32_t)c, (uint32_t)d, (uint32_t)e, (uint32_t)f);
}
#define hsys(n, ...) hsys_n(n, ##__VA_ARGS__, 0, 0, 0, 0, 0, 0)
#define hsys_n(n, a, b, c, d, e, f, ...) hsys6((n), (long)(a), (long)(b), (long)(c), (long)(d), (long)(e), (long)(f))

// Linux x86_64 sigcontext and ucontext prefix, independent of the compiler's pointer size.
typedef struct {
	uint64_t regs[15]; // r8..r15, rdi,rsi,rbp,rbx,rdx,rax,rcx
	uint64_t sp, pc, pstate, segments, err, trapno, oldmask, fault_address;
	uint64_t fpstate, reserved[8];
} hsigcontext;
typedef struct {
	uint64_t flags, link, ss_sp, ss_flags, ss_size;
	hsigcontext mc;
	uint64_t sigmask;
} hucontext;
#define HRT_SETITIMER 38
#include "../hrt_lp64.h"
