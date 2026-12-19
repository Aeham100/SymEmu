#define __INCLUDE_NTHREADBASE_DEFINES__
#include "nk_priv.h"

static_assert(_FOFF(TWin32ExcInfo, iX) == 32 && _FOFF(TWin32ExcInfo, iSp) == 280 && _FOFF(TWin32ExcInfo, iPc) == 288 &&
              _FOFF(TWin32ExcInfo, iPstate) == 296 && sizeof(TWin32ExcInfo) == 304, "AMD64 exception record layout (asm below)");

extern "C" void NThread__Diverted();
extern "C" TUint64 NThread__DivertPc()
	{
	return static_cast<NThread*>(TheScheduler.iCurrentThread)->iDivertPc;
	}

extern "C" void DivertHook();
extern "C" void HostedExcTrampoline();
volatile TUint32 HostedDiversions;		// count of context diversions (tests check the path ran)

void NThread::ApplyDiversion()
	{
	// Called with interrupts disabled and kernel locked, the thread host-suspended (parked in the suspend handler with
	// its context saved). [inferred] never inside a nucleus call holding the nucleus's lock: diversions are applied to
	// threads outside the kernel (iInKernel 0) or at kernel exit, and the kernel calls the nucleus only from inside.
	__NK_ASSERT_ALWAYS(TheScheduler.iKernCSLocked == 1);
	if (iDiverted)
		return;
	hucontext* c = iLx->iCtx;
	__NK_ASSERT_ALWAYS(c != NULL);
	__NK_ASSERT_ALWAYS(iDivertReturn == NULL);
	iDivertPc = c->mc.pc;
	iDivertReturn = (TAny*)1;			// "a diversion is pending" (the generic code tests for non-null)
	c->mc.pc = (TUint32)&DivertHook;
	iDiverted = ETrue;
	++HostedDiversions;
	}

void LxCpuExcResumeFixup(TWin32ExcInfo*)
	{
	}

volatile TUint32 HostedExceptions;		// hardware exceptions handed to the kernel (tests)

// called by the fault signal handler on the faulting host thread; EFalse: not a nanothread exception the kernel can
// take (the handler dumps and exits)
TBool HostedNThreadException(TInt aSig, TUint32 aAddr, hucontext* aUc)
	{
	SLxThread* lx = LxSelf();
	if (!lx || !lx->iNThread || lx->iNThread != TheScheduler.iCurrentThread)
		return EFalse;
	NThread& me = *lx->iNThread;
	if (!me.iHandlers || !me.iHandlers->iExceptionHandler)
		return EFalse;
	hsigcontext& c = aUc->mc;
	if (c.sp >= 0x100000000ull)
		return EFalse;					// not on a stack the kernel can address: report it as a fault
	if (me.iDiverted && me.iDivert)
		{
		// being forced to exit: run the diversion (as Win32)
		__NK_ASSERT_ALWAYS(TheScheduler.iKernCSLocked == 1);
		c.pc = (TUint32)&DivertHook;
		return ETrue;
		}
	if (me.iDiverted)
		{
		// prodded to pick up callbacks: LeaveKernel in the handler does that
		__NK_ASSERT_ALWAYS(TheScheduler.iKernCSLocked == 1);
		if (c.pc == (TUint32)&DivertHook)
			c.pc = me.iDivertPc;
		me.iDiverted = EFalse;
		me.iDivertReturn = NULL;
		EnterKernel(FALSE);
		}
	else
		{
		EnterKernel(FALSE);
		TheScheduler.iKernCSLocked = 1;	// no preemption until the trampoline runs
		}
	// the record below the faulting sp, leaving a gap for the resume address
	TUint32 rec = ((TUint32)c.sp - 16 - sizeof(TWin32ExcInfo)) & ~15u;
	TWin32ExcInfo& x = *(TWin32ExcInfo*)rec;
	memclr(&x, sizeof(x));
	x.iExcCode = aSig;
	x.iExcDataAddress = aAddr;
	for (TInt i = 0; i < 15; ++i)
		x.iX[i] = c.regs[i];
	x.iSp = c.sp;
	x.iPc = c.pc;
	x.iPstate = c.pstate;
	++HostedExceptions;
	x.iX[29] = c.regs[10];
	c.regs[8] = rec; // RDI
	c.sp = rec;
	c.pc = (TUint32)&HostedExcTrampoline;
	return ETrue;
	}
