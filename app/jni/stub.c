/* libc.so de mentira só para o linker: em execução vale a libc do Android. */
#define F(n) void n(void){}
F(open)F(close)F(grantpt)F(unlockpt)F(ptsname_r)F(ioctl)F(fork)F(sigfillset)F(sigprocmask)F(setsid)F(exit)F(_exit)F(dup2)F(opendir)F(dirfd)F(readdir)F(closedir)F(atoi)F(clearenv)F(putenv)F(chdir)F(strerror)F(strlen)F(strdup)F(malloc)F(free)F(write)F(execvp)F(waitpid)F(__errno)
