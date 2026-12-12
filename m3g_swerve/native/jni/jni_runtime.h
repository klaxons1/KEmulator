#ifndef KEMULATOR_SWERVE_JNI_RUNTIME_H
#define KEMULATOR_SWERVE_JNI_RUNTIME_H

#include <jni.h>
#include <stdint.h>
#include <string.h>

#include "platform/jbni_objects.h"

#ifdef __cplusplus
extern "C" {
#endif

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved);
JNIEXPORT void JNICALL JNI_OnUnload(JavaVM *vm, void *reserved);

JNIEnv *swv_jni_current_env(void);
void swv_jni_flush_fields_from(unsigned mark);
unsigned swv_jni_field_scope_mark(void);

uint32_t SWV_RegisterHandle(void *handle);
void *SWV_ResolveHandle(uint32_t token);
void SWV_ReleaseHandle(uint32_t token);

/* Shared KNI/JNI compatibility helpers used by the generated entry points. */
JbRef JbedKNI_VerifyObject(JbRef ref, int kind);
JbRef JbedKNI_NewUtfString(const char *bytes, int replace_slashes);
int JbedKNI_ThrowNew(const char *class_name, JbRef message);
void JbedKNI_FatalError(const char *message);
JbRef JbedKNI_LookupClass(const char *name);
JbRef JbedKNI_GetObjectClass(JbRef object);
unsigned JbedKNI_GetArrayLength(JbRef array);
JbRef JbedKNI_VerifyArray(JbRef array, int index, int kind, JbRef value);
void JbedKNI_DeleteLocalRef(JbRef ref);
void JbedKNI_VerifyArraySetObj(JbRef array, int index, int kind, JbRef value);
void JbedKNI_VerifyArrayCopy(JbRef array, unsigned offset, unsigned size, void *native, int to_java);

int swv_jni_bind_back_buffer(JbRef graphics3d, JbRef pixels, int width, int height,
                             int crop_x, int crop_y, int crop_width, int crop_height,
                             void **native_pixels);
void swv_jni_update_back_buffer(JbRef target, int load, void **native_pixels);
void swv_jni_get_back_buffer(JbRef target, unsigned *width, unsigned *height,
                             unsigned *stride, void **native_pixels);
void swv_jni_flush_back_buffer_for_target(JbRef target);
void swv_jni_flush_back_buffer_for_graphics3d(JbRef graphics3d);
void swv_jni_release_back_buffer(JbRef graphics3d);
void swv_jni_release_all_back_buffers(void);

#ifdef __cplusplus
}

class SwvScopedNativeCall {
public:
    SwvScopedNativeCall(JNIEnv *env, const JbRef *parameters, unsigned count);
    ~SwvScopedNativeCall();

    SwvScopedNativeCall(const SwvScopedNativeCall &) = delete;
    SwvScopedNativeCall &operator=(const SwvScopedNativeCall &) = delete;

private:
    JNIEnv *previous_env_;
    JbRef *previous_parameters_;
    void **previous_roots_;
    unsigned field_mark_;
    bool local_frame_pushed_;
    bool native_mutex_locked_;
};

static inline JbRef swv_jni_pack_ref(jobject value)
{
    return static_cast<JbRef>(reinterpret_cast<uintptr_t>(value));
}

static inline JbRef swv_jni_pack_int(jint value)
{
    return static_cast<JbRef>(static_cast<uint32_t>(value));
}

static inline JbRef swv_jni_pack_boolean(jboolean value)
{
    return static_cast<JbRef>(value ? 1u : 0u);
}

static inline JbRef swv_jni_pack_byte(jbyte value)
{
    return static_cast<JbRef>(static_cast<uint32_t>(static_cast<int32_t>(value)));
}

static inline JbRef swv_jni_pack_short(jshort value)
{
    return static_cast<JbRef>(static_cast<uint32_t>(static_cast<int32_t>(value)));
}

static inline JbRef swv_jni_pack_char(jchar value)
{
    return static_cast<JbRef>(value);
}

static inline JbRef swv_jni_pack_long(jlong value)
{
#if UINTPTR_MAX >= UINT64_MAX
    return static_cast<JbRef>(static_cast<uint64_t>(value));
#else
    (void)value; /* Scalar long methods are rejected by the bridge generator on 32-bit KNI. */
    return 0;
#endif
}

static inline JbRef swv_jni_pack_float(jfloat value)
{
    JbRef slot = 0;
    memcpy(&slot, &value, sizeof(value));
    return slot;
}

static inline JbRef swv_jni_pack_double(jdouble value)
{
#if UINTPTR_MAX >= UINT64_MAX
    JbRef slot = 0;
    memcpy(&slot, &value, sizeof(value));
    return slot;
#else
    (void)value; /* Scalar double methods are rejected by the bridge generator on 32-bit KNI. */
    return 0;
#endif
}

static inline jfloat swv_jni_unpack_float(uint32_t bits)
{
    jfloat value;
    memcpy(&value, &bits, sizeof(value));
    return value;
}

static inline jdouble swv_jni_unpack_double(uint64_t bits)
{
    jdouble value;
    memcpy(&value, &bits, sizeof(value));
    return value;
}
#endif

#endif
