// The signal trampoline must accept an edited RIP and RAX while restoring flags and other registers.
#include <nk_priv.h>
static NThread initial;
static volatile TInt calls;
static void handler(TAny* record, NThread*)
	{
	TWin32ExcInfo& x = *(TWin32ExcInfo*)record;
	HCHECK(x.iExcCode == SIGSEGV && x.iExcDataAddress == 0x140, "fault at 0x140");
	HCHECK(x.iX[4] == 0x1234567887654321ull, "full R12 in exception record");
	x.iX[13] = 0x1234 + ++calls;
	x.iPc += 3; // mov (%rax),%rax
	}
static const SNThreadHandlers handlers = { NULL, NULL, &handler, NULL };
int main(int, char**)
	{
	SNThreadCreateInfo info;
	memclr(&info, sizeof(info));
	info.iTimeslice = -1;
	info.iHandlers = &handlers;
	NTimerQ::Init1(1000);
	NKern::Init(&initial, info);
	for (int i = 1; i <= 2; ++i)
		{
		TUint64 result, saved;
		unsigned char z;
		__asm__ volatile("movabs $0x1234567887654321,%%r12; mov $0x140,%%eax; cmp %%eax,%%eax;"
		                 "mov (%%rax),%%rax; setz %1; mov %%r12,%2"
		                 : "=&a"(result), "=&q"(z), "=&r"(saved) :: "r12", "cc", "memory");
		HCHECK(result == 0x1234u + i && z == 1 && saved == 0x1234567887654321ull, "resume %d", i);
		HCHECK(!TheScheduler.iKernCSLocked, "kernel unlocked");
		}
	return htest_done();
	}
