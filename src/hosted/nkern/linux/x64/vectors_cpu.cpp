#include "nk_priv.h"

void LxCpuRetargetBTrace(TInt)
	{
	}

// the ARM build's svc trap and stub patcher (arm/vectors_cpu.cpp); no ARM code runs natively on this CPU
TInt HostedExecTrapInit(TLinAddr, TLinAddr)
	{
	return KErrNotSupported;
	}
