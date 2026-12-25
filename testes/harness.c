#define _GNU_SOURCE
#include <jni.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <poll.h>
#include <time.h>
#include <dlfcn.h>
typedef struct{int n;char**v;}Arr;
static jclass fc(JNIEnv*e,const char*n){return 0;} static jint tn(JNIEnv*e,jclass c,const char*m){printf("THROW %s\n",m);return 0;}
static jsize gl(JNIEnv*e,jarray a){return ((Arr*)a)->n;} static jobject go(JNIEnv*e,jobjectArray a,jsize i){return (jobject)((Arr*)a)->v[i];}
static const char*gs(JNIEnv*e,jstring s,jboolean*b){return (char*)s;} static void rs(JNIEnv*e,jstring s,const char*c){} static void dl(JNIEnv*e,jobject o){}
static void si(JNIEnv*e,jintArray a,jsize s,jsize n,const jint*p){*(jint*)a=*p;}
static double now(){struct timespec t;clock_gettime(CLOCK_MONOTONIC,&t);return t.tv_sec+t.tv_nsec/1e9;}
int main(int c,char**v){ /* harness lib script -- env.. -- args.. */
 struct JNINativeInterface_ t={0}; t.FindClass=fc;t.ThrowNew=tn;t.GetArrayLength=gl;t.GetObjectArrayElement=go;t.GetStringUTFChars=gs;t.ReleaseStringUTFChars=rs;t.DeleteLocalRef=dl;t.SetIntArrayRegion=si;
 JNIEnv env=&t; void*h=dlopen(v[1],RTLD_NOW); if(!h){puts(dlerror());return 1;}
 jint(*cs)(JNIEnv*,jclass,jstring,jstring,jobjectArray,jobjectArray,jintArray,jint,jint,jint,jint)=dlsym(h,"Java_com_termux_terminal_JNI_createSubprocess");
 jint(*wf)(JNIEnv*,jclass,jint)=dlsym(h,"Java_com_termux_terminal_JNI_waitFor");
 int i=4;Arr en={0,v+i};while(strcmp(v[i],"--"))i++,en.n++; i++; Arr ar={c-i,v+i}; jint pid=0;
 FILE*f=fopen(v[2],"r"); char line[4096]; double t0=now();
 int fd=cs(&env,0,(jstring)v[i-0+0]?(jstring)getenv("CMD"):0,(jstring)"/data/files",(jobjectArray)&ar,(jobjectArray)&en,(jintArray)&pid,30,110,10,20);
 int seen=0,q=0; char buf[8192]; int first=1; double last=now(),sent=0;
 for(;;){ struct pollfd p={fd,POLLIN,0}; int r=poll(&p,1,200);
  if(r>0){int n=read(fd,buf,sizeof buf); if(n<=0)break; fwrite(buf,1,n,stdout); fflush(stdout); if(sent==0||now()-sent>0.6||memmem(buf,n,"\xee\x82\xb0",3))seen=1; last=now();}
  else if(now()-last>(seen?3:150)){ if(first)fprintf(stderr,"\n##PROMPT %.1fs\n",last-t0); else fprintf(stderr,"\n##CMD %.1fs\n",last-sent); first=0;
    if(!fgets(line,sizeof line,f)){if(q++>5)break; last=now(); continue;} line[strcspn(line,"\n")]='\r'; write(fd,line,strlen(line)); sent=last=now(); seen=0; }
 }
 printf("\nEXIT %d\n",wf(&env,0,pid)); return 0; }
