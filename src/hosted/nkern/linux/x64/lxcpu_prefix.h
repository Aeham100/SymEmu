#pragma once
#define __crash() __asm__ volatile("ud2" ::: "memory")
// RBX, RBP, R12..15, RSP, RIP
#define EXC_TRAP_CTX_SZ 16
