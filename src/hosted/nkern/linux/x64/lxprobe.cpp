#define __INCLUDE_NTHREADBASE_DEFINES__
#include <nk_priv.h>

// A fault on the copy instruction alone resumes at its error return. The
// regular trap path still handles unrelated faults, including in the caller.
extern "C" TInt HostedCopyBytes(TAny*, const TAny*, TUint32);
extern "C" char HostedCopyInsn[], HostedCopyFailed[];
TBool (*HostedSignalHook)(TInt aSig, TUint32 aAddr, TAny* aUc);
TBool LxCpuFaultFixup(TInt aSig, hucontext* aUc)
	{
	if ((aSig == SIGSEGV || aSig == SIGBUS) && aUc->mc.pc == (TUint32)HostedCopyInsn)
		{
		aUc->mc.pc = (TUint32)HostedCopyFailed;
		return ETrue;
		}
	return HostedSignalHook && HostedSignalHook(aSig, (TUint32)aUc->mc.fault_address, aUc);
	}

TUint32 HostedSafeCopyFaults;
extern "C" TInt LxCpuSafeCopy(TAny* aDst, const TAny* aSrc, TUint32 aLen)
	{
	if ((TUint64)(TUint32)aDst + aLen <= (1ull << 32) &&
	    (TUint64)(TUint32)aSrc + aLen <= (1ull << 32) &&
	    HostedCopyBytes(aDst, aSrc, aLen) == 0)
		return KErrNone;
	__atomic_fetch_add(&HostedSafeCopyFaults, 1, __ATOMIC_RELAXED);
	return KErrBadDescriptor;
	}

TInt HostedProbeHits;
TInt HostedAddProbe(TUint32)
	{
	return KErrNotSupported;		// probes on guest code: a translator feature (plan 5.5, P3)
	}
TInt HostedAddProbeIf(TUint32, TInt, TUint32)
	{
	return KErrNotSupported;
	}
volatile TUint32 HostedArm11Emulated;

// lxhost.cpp FaultHandler: the per-page execute grant for user data (arm/lxprobe.cpp, HOSTED_DATA_NOEXEC) is a 32-bit
// ARM host's: here guest code is never run natively (the translator reads it), so no fetch fault is ever a grant
volatile TUint32 HostedExecGrants;
TBool HostedExecGrant(TLinAddr, hucontext*)
	{
	return EFalse;
	}
TInt HostedAddCapture(TUint32, TUint32)
	{
	return KErrNotSupported;		// block capture on guest code: the translator's (P3)
	}

void LxCpuDumpFault(hucontext* u, TLinAddr addr, TLinAddr lo)
	{
	hprintf("  rip %llx rsp %llx rbp %llx rax %llx%s\n", u->mc.pc, u->mc.sp, u->mc.regs[10], u->mc.regs[13],
	        lo && addr >= lo && addr < lo + 4096 ? "  STACK OVERFLOW (guard page)" : "");
	}
