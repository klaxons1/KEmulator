#ifndef KEMULATOR_SWERVE_JBNI_OBJECTS_H
#define KEMULATOR_SWERVE_JBNI_OBJECTS_H

#include <stdint.h>

#if defined(_MSC_VER)
#define SWV_THREAD_LOCAL __declspec(thread)
#elif defined(__cplusplus)
#define SWV_THREAD_LOCAL thread_local
#else
#define SWV_THREAD_LOCAL _Thread_local
#endif

typedef uintptr_t JbRef;

#ifdef __cplusplus
extern "C" {
#endif

/* JNI local references are opaque pointer-sized handles, not native Swerve pointers. */
extern SWV_THREAD_LOCAL JbRef *Jbed_ParamPtr;
extern SWV_THREAD_LOCAL void **Jbed_nativeCallStateAdr;

#ifdef __cplusplus
}
#endif

#endif
