#pragma once
#ifndef __ASSEMBLER__
#ifndef MSG_COPY
#define MSG_COPY 040000
#endif
#ifndef TEMP_FAILURE_RETRY
#define TEMP_FAILURE_RETRY(e) ({ long r_; do r_=(long)(e); while(r_==-1L && errno==EINTR); r_; })
#endif
#endif
