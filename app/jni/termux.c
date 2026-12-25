/* Cria o pseudo-terminal e o processo do shell. Derivado de termux-app (terminal-emulator, Apache 2.0),
 * reescrito sem cabeçalhos da libc para compilar sem o NDK: estruturas do kernel arm64. */
#include <jni.h>
typedef unsigned long size_t_; typedef struct DIR DIR;
struct ktermios { unsigned iflag, oflag, cflag, lflag; unsigned char line, cc[19]; };
struct winsz { unsigned short row, col, xp, yp; };
struct dirent64_ { unsigned long ino; long off; unsigned short reclen; unsigned char type; char name[256]; };
extern int open(const char*, int, ...), close(int), grantpt(int), unlockpt(int), ptsname_r(int, char*, size_t_), ioctl(int, int, ...);
extern int fork(void), setsid(void), dup2(int,int), dirfd(DIR*), closedir(DIR*), atoi(const char*), clearenv(void), putenv(char*), chdir(const char*);
extern int sigfillset(void*), sigprocmask(int, const void*, void*), execvp(const char*, char* const*), waitpid(int, int*, int);
extern void exit(int) __attribute__((noreturn)), _exit(int) __attribute__((noreturn));
extern DIR* opendir(const char*); extern struct dirent64_* readdir(DIR*);
extern char *strerror(int), *strdup(const char*); extern size_t_ strlen(const char*); extern void *malloc(size_t_); extern void free(void*);
extern long write(int, const void*, size_t_); extern int* __errno(void);
#define O_RDWR 2
#define O_CLOEXEC 02000000
#define TCGETS 0x5401
#define TCSETS 0x5402
#define TIOCSWINSZ 0x5414
#define IXON 0002000
#define IXOFF 0010000
#define IUTF8 0040000
#define SIG_UNBLOCK 1

static int fail(JNIEnv* env, const char* m) {
    jclass c = (*env)->FindClass(env, "java/lang/RuntimeException");
    (*env)->ThrowNew(env, c, m);
    return -1;
}
static void say(const char* s) { write(2, s, strlen(s)); }
static void die(const char* what, const char* arg) {
    int e = *__errno();
    say(what); say(" \""); say(arg); say("\": "); say(strerror(e)); say("\r\n");
}

static int spawn(JNIEnv* env, const char* cmd, const char* cwd, char* const argv[], char** envp, int* pid_out, struct winsz sz) {
    int ptm = open("/dev/ptmx", O_RDWR | O_CLOEXEC);
    if (ptm < 0) return fail(env, "Cannot open /dev/ptmx");
    char dev[64];
    if (grantpt(ptm) || unlockpt(ptm) || ptsname_r(ptm, dev, sizeof dev)) { close(ptm); return fail(env, "Cannot set up pty"); }
    struct ktermios t;
    if (ioctl(ptm, TCGETS, &t) == 0) {
        t.iflag |= IUTF8;
        t.iflag &= ~(unsigned)(IXON | IXOFF);
        ioctl(ptm, TCSETS, &t);
    }
    ioctl(ptm, TIOCSWINSZ, &sz);
    int pid = fork();
    if (pid < 0) { close(ptm); return fail(env, "Fork failed"); }
    if (pid > 0) { *pid_out = pid; return ptm; }

    unsigned long set[16];
    sigfillset(set);
    sigprocmask(SIG_UNBLOCK, set, 0);
    close(ptm);
    setsid();
    int pts = open(dev, O_RDWR);
    if (pts < 0) _exit(255);
    dup2(pts, 0); dup2(pts, 1); dup2(pts, 2);
    DIR* d = opendir("/proc/self/fd");
    if (d) {
        int self = dirfd(d);
        struct dirent64_* e;
        while ((e = readdir(d))) { int fd = atoi(e->name); if (fd > 2 && fd != self) close(fd); }
        closedir(d);
    }
    clearenv();
    if (envp) for (; *envp; ++envp) putenv(*envp);
    if (chdir(cwd)) die("chdir", cwd);
    execvp(cmd, argv);
    die("exec", cmd);
    _exit(1);
}

static char** strings(JNIEnv* env, jobjectArray a) {
    jsize n = a ? (*env)->GetArrayLength(env, a) : 0;
    char** v = malloc((size_t_)(n + 1) * sizeof(char*));
    if (!v) return 0;
    for (jsize i = 0; i < n; i++) {
        jstring s = (jstring)(*env)->GetObjectArrayElement(env, a, i);
        const char* u = (*env)->GetStringUTFChars(env, s, 0);
        v[i] = strdup(u ? u : "");
        if (u) (*env)->ReleaseStringUTFChars(env, s, u);
        (*env)->DeleteLocalRef(env, s);
    }
    v[n] = 0;
    return v;
}
static void drop(char** v) { if (v) { for (char** p = v; *p; ++p) free(*p); free(v); } }
static struct winsz size_of(jint r, jint c, jint w, jint h) {
    struct winsz s = { (unsigned short)r, (unsigned short)c, (unsigned short)(c * w), (unsigned short)(r * h) };
    return s;
}

JNIEXPORT jint JNICALL Java_com_termux_terminal_JNI_createSubprocess(JNIEnv* env, jclass k, jstring cmd, jstring cwd,
        jobjectArray args, jobjectArray vars, jintArray pidArray, jint rows, jint cols, jint cw, jint ch) {
    char **argv = strings(env, args), **envp = strings(env, vars);
    if (!argv || !envp) return fail(env, "malloc failed");
    const char* d = (*env)->GetStringUTFChars(env, cwd, 0);
    const char* c = (*env)->GetStringUTFChars(env, cmd, 0);
    int pid = 0;
    int fd = spawn(env, c, d, argv, envp, &pid, size_of(rows, cols, cw, ch));
    (*env)->ReleaseStringUTFChars(env, cwd, d);
    (*env)->ReleaseStringUTFChars(env, cmd, c);
    drop(argv); drop(envp);
    if (fd >= 0) { jint p = pid; (*env)->SetIntArrayRegion(env, pidArray, 0, 1, &p); }
    return fd;
}
JNIEXPORT void JNICALL Java_com_termux_terminal_JNI_setPtyWindowSize(JNIEnv* e, jclass k, jint fd, jint r, jint c, jint w, jint h) {
    struct winsz s = size_of(r, c, w, h);
    ioctl(fd, TIOCSWINSZ, &s);
}
JNIEXPORT jint JNICALL Java_com_termux_terminal_JNI_waitFor(JNIEnv* e, jclass k, jint pid) {
    int st = 0;
    while (waitpid(pid, &st, 0) < 0) if (*__errno() != 4 /* EINTR */) return 0;
    if ((st & 0x7f) == 0) return (st >> 8) & 0xff;
    return -(st & 0x7f);
}
JNIEXPORT void JNICALL Java_com_termux_terminal_JNI_close(JNIEnv* e, jclass k, jint fd) { close(fd); }
