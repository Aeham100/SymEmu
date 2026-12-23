// Shared Linux LP64 layouts and nucleus calls used by both ILP32 targets.
#pragma once
static inline int hfork(void) { return hsys(SYS_clone, 17 /* SIGCHLD */, 0, 0, 0, 0); }
#define HMAP_FAILED(p) ((uint32_t)(p) > 0xfffff000u)
int hmunmap(void *a, size_t n);				// back to the nucleus's reservation
// protection of user memory and "discard" (the pages read as zeros again: a decommit): through the nucleus, which
// changes its guest view too (guest-base addressing)
int hprotect(uint32_t a, uint32_t n, int prot);
int hdiscard(uint32_t a, uint32_t n);
// 64-bit file offsets: one register each (hsys64; hsys would zero-extend 32 bits)
static inline int hftruncate(int fd, uint64_t n) { return (int)hsys64(SYS_ftruncate, fd, (int64_t)n, 0, 0, 0, 0); }
static inline int hpread(int fd, void *b, uint32_t n, uint64_t pos) {
	return (int)hsys64(SYS_pread64, fd, (uint32_t)b, n, (int64_t)pos, 0, 0);
}
static inline int hpwrite(int fd, const void *b, uint32_t n, uint64_t pos) {
	return (int)hsys64(SYS_pwrite64, fd, (uint32_t)b, n, (int64_t)pos, 0, 0);
}
static inline int64_t hlseek(int fd, int64_t off, int whence) { return hsys64(SYS_lseek, fd, off, whence, 0, 0, 0); }
static inline int hfallocate(int fd, int mode, uint64_t off, uint64_t len) {
	return (int)hsys64(SYS_fallocate, fd, mode, (int64_t)off, (int64_t)len, 0, 0);
}

// struct __kernel_timespec (64-bit time); struct timeval of a 64-bit process (SO_RCVTIMEO, SO_SNDTIMEO)
typedef struct { int64_t s, ns; } htimespec;
typedef struct { int64_t s, us; } htimeval;
// execve with this ILP32 code's 4-byte pointer arrays: Linux reads 8-byte ones (rt/hrt_cpu.c)
int hexecve(const char *path, const char *const *argv, const char *const *envp);

typedef struct {
	int si_signo, si_errno, si_code, si_pad;
	union {
		struct { uint64_t addr; } fault;				// SIGSEGV/SIGILL/SIGBUS: si_addr
		struct { uint64_t call_addr; int syscall; uint32_t arch; } sys;	// SIGSYS
		uint32_t pad[28];
	};
} hsiginfo;

// sched_setaffinity with a 32-CPU mask: Linux wants a multiple of sizeof(long) = 8 bytes from a 64-bit process
static inline int hrt_setaffinity(int tid, uint32_t cpus) {
	uint64_t m = cpus;
	return hsys(SYS_sched_setaffinity, tid, sizeof m, &m);
}
int hrt_getaffinity(int tid, uint32_t *cpus);
int hsigaltstack(void *base, size_t size);

// ---- host calls into the nucleus (src/hosted/nucleus/nu.h): 64-bit code addresses, fixed-width arguments ----
struct nu_table;
extern const struct nu_table *hrt_nucleus;	// set by _start (start.S)
int64_t nu_call7(uint64_t fn, uint64_t a, uint64_t b, uint64_t c, uint64_t d, uint64_t e, uint64_t f, uint64_t g);	// start.S
// the profiling timer (ITIMER_PROF), period = value = aUs microseconds; struct itimerval of a 64-bit process
static inline int hrt_setitimer_prof(uint32_t aUs) {
	struct { int64_t is, iu, vs, vu; } it = { 0, aUs, 0, aUs };
	return hsys(HRT_SETITIMER, 2 /* ITIMER_PROF */, &it, 0);
}
// struct iovec of a 64-bit process (process_vm_readv/writev)
typedef struct { uint64_t b, n; } hiovec;
static inline hiovec hiov(void *p, size_t n) { hiovec v = { (uint32_t)p, n }; return v; }
