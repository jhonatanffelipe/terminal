#include <stddef.h>
#include <stdio.h>
#include <unistd.h>
#include <sys/prctl.h>
#include <sys/syscall.h>
#include <linux/filter.h>
#include <linux/seccomp.h>
#include <errno.h>
#include <grp.h>
#define T(n) BPF_JUMP(BPF_JMP|BPF_JEQ|BPF_K,n,0,1),BPF_STMT(BPF_RET|BPF_K,SECCOMP_RET_TRAP)
int main(int c,char**v){
 gid_t g[]={3003,9997,20123,50123}; setgroups(4,g); setgid(10123); setuid(10123);
 struct sock_filter f[]={ BPF_STMT(BPF_LD|BPF_W|BPF_ABS,offsetof(struct seccomp_data,nr)),
 T(99)/*set_robust_list*/,T(293)/*rseq*/,T(435)/*clone3*/,T(439)/*faccessat2*/,T(437)/*openat2*/,T(434)/*pidfd_open*/,T(436)/*close_range*/,T(441),T(425),T(426),T(427),T(452)/*fchmodat2*/,
 T(146)/*setuid*/,T(144)/*setgid*/,T(145),T(143),T(147),T(149),T(151),T(152),T(159)/*setgroups*/,T(51)/*chroot*/,T(40)/*mount*/,T(161)/*sethostname*/,T(190),T(194),T(186),
 BPF_STMT(BPF_RET|BPF_K,SECCOMP_RET_ALLOW)};
 struct sock_fprog p={sizeof f/sizeof*f,f}; prctl(PR_SET_NO_NEW_PRIVS,1,0,0,0); if(prctl(PR_SET_SECCOMP,2,&p))perror("seccomp");
 execv(v[1],v+1); perror("exec"); return 1; }
