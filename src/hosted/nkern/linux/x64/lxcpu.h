#pragma once
// FS base belongs to the freestanding runtime. CLONE_SETTLS clears it for a new thread.
inline TUint32 LxCpuGetTls()
	{
	TUint64 p = 0;
	hsys(158, 0x1003, &p); // arch_prctl(ARCH_GET_FS)
	return (TUint32)p;
	}
inline void LxCpuSetTls(TAny* aT)
	{
	if (hsys(158, 0x1002, aT))
		__crash();
	}
inline TUint32 LxCtxPc(const hucontext* u) { return u->mc.pc; }
inline TUint32 LxCtxLr(const hucontext*) { return 0; }
inline TUint32 LxCtxSp(const hucontext* u) { return u->mc.sp; }
inline TUint32 LxCtxFp(const hucontext* u) { return u->mc.regs[10]; }
inline TBool LxCtxThumb(const hucontext*) { return EFalse; }
inline TBool LxCpuFrameNext(TLinAddr& aFp, TLinAddr& aRet)
	{
	const TUint64* f = (const TUint64*)aFp;
	aRet = (TLinAddr)f[1];
	TLinAddr next = (TLinAddr)f[0];
	if (next <= aFp || f[0] >> 32)
		return EFalse;
	aFp = next;
	return ETrue;
	}

// iX[0..14] follow Linux sigcontext order. iX[29,30] are diagnostic FP/LR slots.
#define LX_EXC_REGS TUint32 iPad0; TUint64 iX[31]; TUint64 iSp, iPc, iPstate;
struct TWin32ExcInfo;
void LxCpuExcResumeFixup(TWin32ExcInfo*);
void LxCpuRetargetBTrace(TInt);
TBool LxCpuFaultFixup(TInt, hucontext*);
void LxCpuDumpFault(hucontext*, TLinAddr, TLinAddr);
