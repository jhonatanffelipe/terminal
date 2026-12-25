import pty,os,sys,time,select,pyte,struct,fcntl,termios
def run(steps,home='/tmp/h',cols=100,rows=26,cmd=['zsh']):
    pid,fd=pty.fork()
    if pid==0:
        os.chdir(home); os.execvpe(cmd[0],cmd,dict(HOME=home,USER='jhonatan',TERM='xterm-256color',COLORTERM='truecolor',LANG='C.UTF-8',PATH='/usr/local/bin:/usr/bin:/bin:/usr/sbin:/sbin'))
    fcntl.ioctl(fd,termios.TIOCSWINSZ,struct.pack('HHHH',rows,cols,0,0))
    s=pyte.Screen(cols,rows); st=pyte.ByteStream(s); out=[]
    def pump(t):
        e=time.time()+t
        while time.time()<e:
            if select.select([fd],[],[],0.05)[0]:
                try: st.feed(os.read(fd,65536))
                except OSError: return
    for txt,t in steps:
        if txt: os.write(fd,txt.encode())
        pump(t); out.append([l.rstrip() for l in s.display])
    os.kill(pid,9); return out,s
if __name__=='__main__':
    steps=[('',5),('cd www/atlas\r',1.5),('su',1.2),('\x1b[B',.7),('\x1b[B',.7),('\x1b[A\x1b[A',.7),('\x15ls /usr/',1),('\t',1.2),('\t\t',.8),('\r',1.5),('sudo apt i',1),('\x1b[C',.8),('\x15ls\r',1.5)]
    out,s=run(steps)
    for (k,_),o in zip(steps,out):
        print('=== ',repr(k)); print('\n'.join(l for l in o if l))
