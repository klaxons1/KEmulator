#include "jni_runtime.h"

#include "../swerve/engine.h"
#include "../swerve/java/midp/src/share/native/kni_fields.h"
#include "../swerve/java/midp/src/share/native/swv_kni_helpers.h"

#include <algorithm>
#include <cstddef>
#include <cstdint>
#include <cstdlib>
#include <cstring>
#include <mutex>

extern "C" int swv_register_natives(JNIEnv *env);

extern "C" {
SWV_THREAD_LOCAL JbRef *Jbed_ParamPtr = nullptr;
SWV_THREAD_LOCAL void **Jbed_nativeCallStateAdr = nullptr;
}

namespace {

constexpr uint32_t kHandleIndexMask = 0xffffu;
constexpr uint32_t kHandleSlotCount = 1u << 16;
constexpr size_t kMaxFieldRecords = 256;
constexpr size_t kMaxBackBuffers = 32;
constexpr size_t kNativeRootCount = 2048;

typedef struct {
    void *value;
    uint16_t generation;
} HandleSlot;

struct FieldRecord {
    jclass owner = nullptr;
    jfieldID id = nullptr;
    bool is_static = false;
};

struct FieldScratch {
    FieldId field = 0;
    JbRef target = 0;
    int kind = 0;
    bool valid = false;
    union {
        JbRef reference;
        int32_t integer;
        uint8_t boolean;
    } value{};
};

struct BackBuffer {
    bool active = false;
    jobject graphics3d = nullptr;
    jintArray pixels_array = nullptr;
    int width = 0;
    int height = 0;
    int crop_x = 0;
    int crop_y = 0;
    int crop_width = 0;
    int crop_height = 0;
    uint16_t *pixels = nullptr;
};

JavaVM *g_vm = nullptr;
std::mutex g_native_call_mutex;
std::mutex g_handle_mutex;
std::mutex g_field_mutex;
std::mutex g_back_buffer_mutex;
HandleSlot g_handles[kHandleSlotCount]{};
uint32_t g_next_handle_slot = 1;
FieldRecord g_fields[kMaxFieldRecords]{};
uint32_t g_field_count = 0;
BackBuffer g_back_buffers[kMaxBackBuffers]{};
jclass g_primitive_array_classes[8]{};

thread_local JNIEnv *g_current_env = nullptr;
thread_local FieldScratch g_field_scratch{};
thread_local void *g_native_roots[kNativeRootCount]{};

void throw_new(JNIEnv *env, const char *class_name, const char *message)
{
    if (!env || env->ExceptionCheck()) return;
    jclass exception_class = env->FindClass(class_name);
    if (!exception_class) return;
    env->ThrowNew(exception_class, message ? message : "");
    env->DeleteLocalRef(exception_class);
}

void flush_pending_field()
{
    FieldScratch &pending = g_field_scratch;
    if (!pending.valid) return;

    FieldRecord record{};
    {
        std::lock_guard<std::mutex> lock(g_field_mutex);
        if (pending.field == 0 || pending.field > g_field_count) {
            pending.valid = false;
            return;
        }
        record = g_fields[pending.field - 1];
    }

    pending.valid = false;
    JNIEnv *env = g_current_env;
    if (!env || env->ExceptionCheck() || !record.id) return;
    jobject target = record.is_static
        ? static_cast<jobject>(record.owner)
        : reinterpret_cast<jobject>(static_cast<uintptr_t>(pending.target));
    if (record.is_static) {
        switch (pending.kind) {
        case KNI_FIELD_REFERENCE:
            env->SetStaticObjectField(static_cast<jclass>(record.owner), record.id,
                reinterpret_cast<jobject>(static_cast<uintptr_t>(pending.value.reference)));
            break;
        case KNI_FIELD_BOOLEAN:
            env->SetStaticBooleanField(static_cast<jclass>(record.owner), record.id,
                pending.value.boolean ? JNI_TRUE : JNI_FALSE);
            break;
        case KNI_FIELD_INT:
            env->SetStaticIntField(static_cast<jclass>(record.owner), record.id,
                static_cast<jint>(pending.value.integer));
            break;
        default:
            break;
        }
    } else {
        switch (pending.kind) {
        case KNI_FIELD_REFERENCE:
            env->SetObjectField(target, record.id,
                reinterpret_cast<jobject>(static_cast<uintptr_t>(pending.value.reference)));
            break;
        case KNI_FIELD_BOOLEAN:
            env->SetBooleanField(target, record.id,
                pending.value.boolean ? JNI_TRUE : JNI_FALSE);
            break;
        case KNI_FIELD_INT:
            env->SetIntField(target, record.id, static_cast<jint>(pending.value.integer));
            break;
        default:
            break;
        }
    }
}

FieldRecord field_record(FieldId field)
{
    std::lock_guard<std::mutex> lock(g_field_mutex);
    if (!field || field > g_field_count) return {};
    return g_fields[field - 1];
}

jclass array_class(JNIEnv *env, unsigned index)
{
    if (index >= sizeof(g_primitive_array_classes) / sizeof(g_primitive_array_classes[0]))
        return nullptr;
    return g_primitive_array_classes[index];
}

bool copy_primitive_array(JNIEnv *env, jarray array, unsigned offset, unsigned size,
                          void *native, bool to_java)
{
    if (!env || !array) {
        if (env && !env->ExceptionCheck())
            throw_new(env, "java/lang/NullPointerException", "array is null");
        return false;
    }
    flush_pending_field();
    if (env->ExceptionCheck()) return false;

    struct ArrayKind { const char *signature; unsigned width; };
    static const ArrayKind kinds[] = {
        {"[Z", sizeof(jboolean)}, {"[B", sizeof(jbyte)}, {"[C", sizeof(jchar)},
        {"[S", sizeof(jshort)}, {"[I", sizeof(jint)}, {"[F", sizeof(jfloat)},
        {"[J", sizeof(jlong)}, {"[D", sizeof(jdouble)},
    };
    int selected = -1;
    for (unsigned i = 0; i < sizeof(kinds) / sizeof(kinds[0]); ++i) {
        jclass type = array_class(env, i);
        if (type && env->IsInstanceOf(static_cast<jobject>(array), type)) {
            selected = static_cast<int>(i);
            break;
        }
    }
    if (selected < 0) {
        throw_new(env, "java/lang/IllegalArgumentException", "expected a primitive array");
        return false;
    }

    const unsigned width = kinds[selected].width;
    const jsize length = env->GetArrayLength(array);
    if (env->ExceptionCheck()) return false;
    const uint64_t total = static_cast<uint64_t>(length) * width;
    if (offset % width || size % width || static_cast<uint64_t>(offset) + size > total) {
        throw_new(env, "java/lang/IndexOutOfBoundsException", "array byte range is out of bounds");
        return false;
    }
    const jsize start = static_cast<jsize>(offset / width);
    const jsize count = static_cast<jsize>(size / width);
    if (count && !native) {
        throw_new(env, "java/lang/NullPointerException", "native array buffer is null");
        return false;
    }

    switch (selected) {
    case 0:
        if (to_java) env->SetBooleanArrayRegion(static_cast<jbooleanArray>(array), start, count, static_cast<const jboolean *>(native));
        else env->GetBooleanArrayRegion(static_cast<jbooleanArray>(array), start, count, static_cast<jboolean *>(native));
        break;
    case 1:
        if (to_java) env->SetByteArrayRegion(static_cast<jbyteArray>(array), start, count, static_cast<const jbyte *>(native));
        else env->GetByteArrayRegion(static_cast<jbyteArray>(array), start, count, static_cast<jbyte *>(native));
        break;
    case 2:
        if (to_java) env->SetCharArrayRegion(static_cast<jcharArray>(array), start, count, static_cast<const jchar *>(native));
        else env->GetCharArrayRegion(static_cast<jcharArray>(array), start, count, static_cast<jchar *>(native));
        break;
    case 3:
        if (to_java) env->SetShortArrayRegion(static_cast<jshortArray>(array), start, count, static_cast<const jshort *>(native));
        else env->GetShortArrayRegion(static_cast<jshortArray>(array), start, count, static_cast<jshort *>(native));
        break;
    case 4:
        if (to_java) env->SetIntArrayRegion(static_cast<jintArray>(array), start, count, static_cast<const jint *>(native));
        else env->GetIntArrayRegion(static_cast<jintArray>(array), start, count, static_cast<jint *>(native));
        break;
    case 5:
        if (to_java) env->SetFloatArrayRegion(static_cast<jfloatArray>(array), start, count, static_cast<const jfloat *>(native));
        else env->GetFloatArrayRegion(static_cast<jfloatArray>(array), start, count, static_cast<jfloat *>(native));
        break;
    case 6:
        if (to_java) env->SetLongArrayRegion(static_cast<jlongArray>(array), start, count, static_cast<const jlong *>(native));
        else env->GetLongArrayRegion(static_cast<jlongArray>(array), start, count, static_cast<jlong *>(native));
        break;
    case 7:
        if (to_java) env->SetDoubleArrayRegion(static_cast<jdoubleArray>(array), start, count, static_cast<const jdouble *>(native));
        else env->GetDoubleArrayRegion(static_cast<jdoubleArray>(array), start, count, static_cast<jdouble *>(native));
        break;
    }
    return !env->ExceptionCheck();
}

BackBuffer *find_back_buffer(JNIEnv *env, jobject graphics3d)
{
    if (!env || !graphics3d) return nullptr;
    for (BackBuffer &buffer : g_back_buffers) {
        if (buffer.active && env->IsSameObject(buffer.graphics3d, graphics3d))
            return &buffer;
    }
    return nullptr;
}

void intersect_back_buffer_crop(int width, int height, int x, int y, int crop_width,
                                int crop_height, int *out_x, int *out_y,
                                int *out_width, int *out_height)
{
    const int64_t left = std::max<int64_t>(0, x);
    const int64_t top = std::max<int64_t>(0, y);
    const int64_t right = std::min<int64_t>(width, static_cast<int64_t>(x) + crop_width);
    const int64_t bottom = std::min<int64_t>(height, static_cast<int64_t>(y) + crop_height);
    if (crop_width <= 0 || crop_height <= 0 || right <= left || bottom <= top) {
        *out_x = *out_y = *out_width = *out_height = 0;
        return;
    }
    *out_x = static_cast<int>(left);
    *out_y = static_cast<int>(top);
    *out_width = static_cast<int>(right - left);
    *out_height = static_cast<int>(bottom - top);
}

bool copy_back_buffer_from_java(JNIEnv *env, BackBuffer &buffer)
{
    const size_t count = static_cast<size_t>(buffer.width) * static_cast<size_t>(buffer.height);
    if (count > static_cast<size_t>(INT32_MAX) || count > SIZE_MAX / sizeof(jint)) {
        throw_new(env, "java/lang/IllegalArgumentException", "target dimensions overflow");
        return false;
    }
    auto *source = static_cast<jint *>(std::malloc(count * sizeof(jint)));
    if (count && !source) {
        throw_new(env, "java/lang/OutOfMemoryError", "copying M3G target pixels");
        return false;
    }
    env->GetIntArrayRegion(buffer.pixels_array, 0, static_cast<jsize>(count), source);
    if (env->ExceptionCheck()) {
        std::free(source);
        return false;
    }
    for (size_t i = 0; i < count; ++i) {
        const uint32_t pixel = static_cast<uint32_t>(source[i]);
        const unsigned red = (pixel >> 16) & 0xffu;
        const unsigned green = (pixel >> 8) & 0xffu;
        const unsigned blue = pixel & 0xffu;
        buffer.pixels[i] = static_cast<uint16_t>(((red >> 3) << 11) | ((green >> 2) << 5) | (blue >> 3));
    }
    std::free(source);
    return true;
}

bool copy_back_buffer_to_java(JNIEnv *env, BackBuffer &buffer)
{
    if (buffer.width <= 0 || buffer.height <= 0 || !buffer.pixels || !buffer.pixels_array ||
        buffer.crop_x < 0 || buffer.crop_y < 0 || buffer.crop_width < 0 || buffer.crop_height < 0 ||
        buffer.crop_x > buffer.width - buffer.crop_width ||
        buffer.crop_y > buffer.height - buffer.crop_height) {
        throw_new(env, "java/lang/IllegalArgumentException", "invalid M3G target crop");
        return false;
    }
    const uint64_t count = static_cast<uint64_t>(buffer.width) *
                           static_cast<uint64_t>(buffer.height);
    if (count > static_cast<uint64_t>(INT32_MAX) || count > SIZE_MAX / sizeof(jint)) {
        throw_new(env, "java/lang/IllegalArgumentException", "target dimensions overflow");
        return false;
    }
    if (!buffer.crop_width || !buffer.crop_height) return !env->ExceptionCheck();
    if (static_cast<size_t>(buffer.crop_width) > SIZE_MAX / sizeof(jint)) {
        throw_new(env, "java/lang/IllegalArgumentException", "target row size overflow");
        return false;
    }
    auto *destination = static_cast<jint *>(
        std::malloc(static_cast<size_t>(buffer.crop_width) * sizeof(jint)));
    if (!destination) {
        throw_new(env, "java/lang/OutOfMemoryError", "copying M3G target pixels");
        return false;
    }
    for (int row = 0; row < buffer.crop_height; ++row) {
        const size_t source_offset = static_cast<size_t>(buffer.crop_y + row) *
                                     static_cast<size_t>(buffer.width) +
                                     static_cast<size_t>(buffer.crop_x);
        for (int column = 0; column < buffer.crop_width; ++column) {
            const uint16_t pixel = buffer.pixels[source_offset + static_cast<size_t>(column)];
            const unsigned red = ((pixel >> 11) & 0x1fu) * 255u / 31u;
            const unsigned green = ((pixel >> 5) & 0x3fu) * 255u / 63u;
            const unsigned blue = (pixel & 0x1fu) * 255u / 31u;
            destination[column] = static_cast<jint>(0xff000000u | (red << 16) |
                                                    (green << 8) | blue);
        }
        const jsize array_offset = static_cast<jsize>(
            static_cast<size_t>(buffer.crop_y + row) * static_cast<size_t>(buffer.width) +
            static_cast<size_t>(buffer.crop_x));
        env->SetIntArrayRegion(buffer.pixels_array, array_offset, buffer.crop_width, destination);
        if (env->ExceptionCheck()) {
            std::free(destination);
            return false;
        }
    }
    std::free(destination);
    return true;
}

bool initialize_primitive_array_classes(JNIEnv *env)
{
    static const char *const signatures[] = {"[Z", "[B", "[C", "[S", "[I", "[F", "[J", "[D"};
    for (unsigned i = 0; i < sizeof(signatures) / sizeof(signatures[0]); ++i) {
        jclass local = env->FindClass(signatures[i]);
        if (!local) return false;
        g_primitive_array_classes[i] = static_cast<jclass>(env->NewGlobalRef(local));
        env->DeleteLocalRef(local);
        if (!g_primitive_array_classes[i]) return false;
    }
    return true;
}

void release_field_records(JNIEnv *env)
{
    FieldRecord old[kMaxFieldRecords]{};
    uint32_t count;
    {
        std::lock_guard<std::mutex> lock(g_field_mutex);
        count = g_field_count;
        for (uint32_t i = 0; i < count; ++i) {
            old[i] = g_fields[i];
            g_fields[i] = {};
        }
        g_field_count = 0;
    }
    if (env)
        for (uint32_t i = 0; i < count; ++i)
            if (old[i].owner) env->DeleteGlobalRef(old[i].owner);
}

void release_primitive_array_classes(JNIEnv *env)
{
    if (!env) return;
    for (jclass &type : g_primitive_array_classes) {
        if (type) env->DeleteGlobalRef(type);
        type = nullptr;
    }
}

void release_all_handles()
{
    for (uint32_t index = 1; index < kHandleSlotCount; ++index) {
        void *handle = nullptr;
        {
            std::lock_guard<std::mutex> lock(g_handle_mutex);
            HandleSlot &slot = g_handles[index];
            if (!slot.value) continue;
            handle = slot.value;
            slot.value = nullptr;
            if (++slot.generation == 0) slot.generation = 1;
        }
        engine_releaseHandle(handle);
    }
}

} // namespace

extern "C" JNIEnv *swv_jni_current_env(void)
{
    return g_current_env;
}

extern "C" unsigned swv_jni_field_scope_mark(void)
{
    return 0;
}

extern "C" void swv_jni_flush_fields_from(unsigned mark)
{
    (void)mark;
    flush_pending_field();
}

extern "C" uint32_t SWV_RegisterHandle(void *handle)
{
    if (!handle) return 0;
    std::lock_guard<std::mutex> lock(g_handle_mutex);
    for (uint32_t attempts = 0; attempts < kHandleIndexMask; ++attempts) {
        uint32_t index = g_next_handle_slot++;
        if (g_next_handle_slot >= kHandleSlotCount) g_next_handle_slot = 1;
        if (!index) continue;
        HandleSlot &slot = g_handles[index];
        if (slot.value) continue;
        if (!slot.generation) slot.generation = 1;
        slot.value = handle;
        return (static_cast<uint32_t>(slot.generation) << 16) | index;
    }
    throw_new(g_current_env, "java/lang/OutOfMemoryError", "M3G handle table is full");
    return 0;
}

extern "C" void *SWV_ResolveHandle(uint32_t token)
{
    if (!token) return nullptr;
    const uint32_t index = token & kHandleIndexMask;
    const uint32_t generation = token >> 16;
    if (!index || !generation) return nullptr;
    std::lock_guard<std::mutex> lock(g_handle_mutex);
    const HandleSlot &slot = g_handles[index];
    return slot.generation == generation ? slot.value : nullptr;
}

extern "C" void SWV_ReleaseHandle(uint32_t token)
{
    if (!token) return;
    const uint32_t index = token & kHandleIndexMask;
    const uint32_t generation = token >> 16;
    if (!index || !generation) return;
    void *handle = nullptr;
    {
        std::lock_guard<std::mutex> lock(g_handle_mutex);
        HandleSlot &slot = g_handles[index];
        if (slot.generation != generation || !slot.value) return;
        handle = slot.value;
        slot.value = nullptr;
        if (++slot.generation == 0) slot.generation = 1;
    }
    engine_releaseHandle(handle);
}

extern "C" JbRef JbedKNI_VerifyObject(JbRef reference, int kind)
{
    (void)kind;
    flush_pending_field();
    return reference;
}

extern "C" JbRef JbedKNI_NewUtfString(const char *bytes, int replace_slashes)
{
    (void)replace_slashes;
    flush_pending_field();
    JNIEnv *env = g_current_env;
    return env ? static_cast<JbRef>(reinterpret_cast<uintptr_t>(env->NewStringUTF(bytes ? bytes : ""))) : 0;
}

extern "C" int JbedKNI_ThrowNew(const char *class_name, JbRef message)
{
    flush_pending_field();
    JNIEnv *env = g_current_env;
    if (!env || env->ExceptionCheck()) return -1;
    jclass exception_class = env->FindClass(class_name ? class_name : "java/lang/RuntimeException");
    if (!exception_class) return -1;
    const char *text = "";
    jstring string = reinterpret_cast<jstring>(static_cast<uintptr_t>(message));
    const char *utf = string ? env->GetStringUTFChars(string, nullptr) : nullptr;
    if (utf) text = utf;
    const jint result = env->ThrowNew(exception_class, text);
    if (utf) env->ReleaseStringUTFChars(string, utf);
    env->DeleteLocalRef(exception_class);
    return result;
}

extern "C" void JbedKNI_FatalError(const char *message)
{
    if (g_current_env) g_current_env->FatalError(message ? message : "Swerve JNI runtime failure");
}

extern "C" JbRef JbedKNI_LookupClass(const char *name)
{
    flush_pending_field();
    JNIEnv *env = g_current_env;
    return env ? static_cast<JbRef>(reinterpret_cast<uintptr_t>(env->FindClass(name))) : 0;
}

extern "C" JbRef JbedKNI_GetObjectClass(JbRef object)
{
    flush_pending_field();
    JNIEnv *env = g_current_env;
    if (!env) return 0;
    return static_cast<JbRef>(reinterpret_cast<uintptr_t>(env->GetObjectClass(
        reinterpret_cast<jobject>(static_cast<uintptr_t>(object)))));
}

extern "C" unsigned JbedKNI_GetArrayLength(JbRef array)
{
    flush_pending_field();
    JNIEnv *env = g_current_env;
    if (!env) return 0;
    return static_cast<unsigned>(env->GetArrayLength(reinterpret_cast<jarray>(static_cast<uintptr_t>(array))));
}

extern "C" JbRef JbedKNI_VerifyArray(JbRef array, int index, int kind, JbRef value)
{
    (void)kind;
    (void)value;
    flush_pending_field();
    JNIEnv *env = g_current_env;
    if (!env) return 0;
    jobject element = env->GetObjectArrayElement(
        reinterpret_cast<jobjectArray>(static_cast<uintptr_t>(array)), index);
    return static_cast<JbRef>(reinterpret_cast<uintptr_t>(element));
}

extern "C" void JbedKNI_DeleteLocalRef(JbRef reference)
{
    flush_pending_field();
    JNIEnv *env = g_current_env;
    if (env && reference)
        env->DeleteLocalRef(reinterpret_cast<jobject>(static_cast<uintptr_t>(reference)));
}

extern "C" void JbedKNI_VerifyArraySetObj(JbRef array, int index, int kind, JbRef value)
{
    (void)kind;
    flush_pending_field();
    JNIEnv *env = g_current_env;
    if (env)
        env->SetObjectArrayElement(reinterpret_cast<jobjectArray>(static_cast<uintptr_t>(array)), index,
            reinterpret_cast<jobject>(static_cast<uintptr_t>(value)));
}

extern "C" void JbedKNI_VerifyArrayCopy(JbRef array, unsigned offset, unsigned size, void *native, int to_java)
{
    copy_primitive_array(g_current_env, reinterpret_cast<jarray>(static_cast<uintptr_t>(array)),
                         offset, size, native, to_java != 0);
}

extern "C" FieldId JbedKNI_GetFieldAddress(JbRef klass, const char *name, const char *descriptor, int flags)
{
    flush_pending_field();
    JNIEnv *env = g_current_env;
    if (!env || !klass || !name || !descriptor) return 0;
    jclass java_class = reinterpret_cast<jclass>(static_cast<uintptr_t>(klass));
    const bool is_static = (flags & 8) != 0;
    jfieldID field = is_static ? env->GetStaticFieldID(java_class, name, descriptor)
                              : env->GetFieldID(java_class, name, descriptor);
    if (!field) return 0;
    jclass owner = static_cast<jclass>(env->NewGlobalRef(java_class));
    if (!owner) return 0;
    std::lock_guard<std::mutex> lock(g_field_mutex);
    if (g_field_count >= kMaxFieldRecords) {
        env->DeleteGlobalRef(owner);
        throw_new(env, "java/lang/OutOfMemoryError", "too many cached Swerve fields");
        return 0;
    }
    g_fields[g_field_count] = {owner, field, is_static};
    return ++g_field_count;
}

extern "C" void *JbedKNI_VerifyField(JbRef object, FieldId field, int kind, JbRef value)
{
    (void)value;
    flush_pending_field();
    JNIEnv *env = g_current_env;
    FieldRecord record = field_record(field);
    if (!env || !record.id) {
        if (env) throw_new(env, "java/lang/NoSuchFieldError", "invalid cached Swerve field");
        g_field_scratch.value.reference = 0;
        return &g_field_scratch.value;
    }
    jobject target = record.is_static ? static_cast<jobject>(record.owner)
        : reinterpret_cast<jobject>(static_cast<uintptr_t>(object));
    g_field_scratch.field = field;
    g_field_scratch.target = object;
    g_field_scratch.kind = kind;
    g_field_scratch.valid = true;
    switch (kind) {
    case KNI_FIELD_REFERENCE:
        g_field_scratch.value.reference = static_cast<JbRef>(reinterpret_cast<uintptr_t>(
            record.is_static ? env->GetStaticObjectField(static_cast<jclass>(record.owner), record.id)
                             : env->GetObjectField(target, record.id)));
        return &g_field_scratch.value.reference;
    case KNI_FIELD_BOOLEAN:
        g_field_scratch.value.boolean = static_cast<uint8_t>(
            (record.is_static ? env->GetStaticBooleanField(static_cast<jclass>(record.owner), record.id)
                              : env->GetBooleanField(target, record.id)) != JNI_FALSE);
        return &g_field_scratch.value.boolean;
    case KNI_FIELD_INT:
        g_field_scratch.value.integer = static_cast<int32_t>(
            record.is_static ? env->GetStaticIntField(static_cast<jclass>(record.owner), record.id)
                             : env->GetIntField(target, record.id));
        return &g_field_scratch.value.integer;
    default:
        g_field_scratch.valid = false;
        throw_new(env, "java/lang/IllegalArgumentException", "unsupported Swerve field type");
        return &g_field_scratch.value;
    }
}

extern "C" int swv_jni_bind_back_buffer(JbRef graphics3d, JbRef pixels, int width, int height,
                                          int crop_x, int crop_y, int crop_width, int crop_height,
                                          void **native_pixels)
{
    JNIEnv *env = g_current_env;
    if (native_pixels) *native_pixels = nullptr;
    if (!env || !graphics3d || !pixels) {
        throw_new(env, "java/lang/NullPointerException", "graphics target or pixel array is null");
        return 0;
    }
    if (width <= 0 || height <= 0 || width > INT32_MAX / 2) {
        throw_new(env, "java/lang/IllegalArgumentException", "invalid M3G target dimensions");
        return 0;
    }
    const uint64_t count64 = static_cast<uint64_t>(width) * static_cast<uint64_t>(height);
    if (count64 > static_cast<uint64_t>(INT32_MAX) || count64 > SIZE_MAX / sizeof(uint16_t) ||
        count64 > SIZE_MAX / sizeof(jint)) {
        throw_new(env, "java/lang/IllegalArgumentException", "M3G target dimensions overflow");
        return 0;
    }
    const size_t count = static_cast<size_t>(count64);
    int clipped_x, clipped_y, clipped_width, clipped_height;
    intersect_back_buffer_crop(width, height, crop_x, crop_y, crop_width, crop_height,
                               &clipped_x, &clipped_y, &clipped_width, &clipped_height);
    jintArray pixel_array = reinterpret_cast<jintArray>(static_cast<uintptr_t>(pixels));
    if (env->GetArrayLength(pixel_array) < static_cast<jsize>(count)) {
        throw_new(env, "java/lang/IllegalArgumentException", "pixel array is smaller than the target");
        return 0;
    }

    swv_jni_release_back_buffer(graphics3d);

    auto *native_buffer = static_cast<uint16_t *>(std::malloc(count * sizeof(uint16_t)));
    auto *source = static_cast<jint *>(std::malloc(count * sizeof(jint)));
    if (!native_buffer || !source) {
        std::free(native_buffer);
        std::free(source);
        throw_new(env, "java/lang/OutOfMemoryError", "allocating M3G target buffer");
        return 0;
    }
    env->GetIntArrayRegion(pixel_array, 0, static_cast<jsize>(count), source);
    if (env->ExceptionCheck()) {
        std::free(native_buffer);
        std::free(source);
        return 0;
    }
    for (size_t i = 0; i < count; ++i) {
        const uint32_t pixel = static_cast<uint32_t>(source[i]);
        native_buffer[i] = static_cast<uint16_t>((((pixel >> 16) & 0xffu) >> 3) << 11 |
                                                  (((pixel >> 8) & 0xffu) >> 2) << 5 |
                                                  ((pixel & 0xffu) >> 3));
    }
    std::free(source);

    jobject global_graphics = env->NewGlobalRef(reinterpret_cast<jobject>(static_cast<uintptr_t>(graphics3d)));
    jintArray global_pixels = static_cast<jintArray>(env->NewGlobalRef(pixel_array));
    if (!global_graphics || !global_pixels) {
        if (global_graphics) env->DeleteGlobalRef(global_graphics);
        if (global_pixels) env->DeleteGlobalRef(global_pixels);
        std::free(native_buffer);
        return 0;
    }

    bool stored = false;
    {
        std::lock_guard<std::mutex> lock(g_back_buffer_mutex);
        for (BackBuffer &buffer : g_back_buffers) {
            if (!buffer.active) {
                buffer = {true, global_graphics, global_pixels, width, height,
                          clipped_x, clipped_y, clipped_width, clipped_height, native_buffer};
                stored = true;
                break;
            }
        }
    }
    if (!stored) {
        env->DeleteGlobalRef(global_graphics);
        env->DeleteGlobalRef(global_pixels);
        std::free(native_buffer);
        throw_new(env, "java/lang/OutOfMemoryError", "too many active M3G targets");
        return 0;
    }
    if (native_pixels) *native_pixels = native_buffer;
    return 1;
}

extern "C" void swv_jni_update_back_buffer(JbRef graphics3d, int load, void **native_pixels)
{
    JNIEnv *env = g_current_env;
    if (native_pixels) *native_pixels = nullptr;
    if (!env || !graphics3d) return;
    std::lock_guard<std::mutex> lock(g_back_buffer_mutex);
    BackBuffer *buffer = find_back_buffer(env,
        reinterpret_cast<jobject>(static_cast<uintptr_t>(graphics3d)));
    if (!buffer) return;
    if (load && !copy_back_buffer_from_java(env, *buffer)) return;
    if (native_pixels) *native_pixels = buffer->pixels;
}

extern "C" void swv_jni_get_back_buffer(JbRef graphics3d, unsigned *width, unsigned *height,
                                          unsigned *stride, void **native_pixels)
{
    JNIEnv *env = g_current_env;
    if (width) *width = 0;
    if (height) *height = 0;
    if (stride) *stride = 0;
    if (native_pixels) *native_pixels = nullptr;
    if (!env || !graphics3d) return;
    std::lock_guard<std::mutex> lock(g_back_buffer_mutex);
    BackBuffer *buffer = find_back_buffer(env,
        reinterpret_cast<jobject>(static_cast<uintptr_t>(graphics3d)));
    if (!buffer) return;
    if (width) *width = static_cast<unsigned>(buffer->width);
    if (height) *height = static_cast<unsigned>(buffer->height);
    if (stride) *stride = static_cast<unsigned>(buffer->width * 2);
    if (native_pixels) *native_pixels = buffer->pixels;
}

extern "C" void swv_jni_flush_back_buffer_for_target(JbRef graphics3d)
{
    swv_jni_flush_back_buffer_for_graphics3d(graphics3d);
}

extern "C" void swv_jni_flush_back_buffer_for_graphics3d(JbRef graphics3d)
{
    JNIEnv *env = g_current_env;
    if (!env || !graphics3d) return;
    std::lock_guard<std::mutex> lock(g_back_buffer_mutex);
    BackBuffer *buffer = find_back_buffer(env,
        reinterpret_cast<jobject>(static_cast<uintptr_t>(graphics3d)));
    if (buffer) copy_back_buffer_to_java(env, *buffer);
}

extern "C" void swv_jni_release_back_buffer(JbRef graphics3d)
{
    JNIEnv *env = g_current_env;
    if (!env || !graphics3d) return;
    BackBuffer old{};
    {
        std::lock_guard<std::mutex> lock(g_back_buffer_mutex);
        BackBuffer *buffer = find_back_buffer(env,
            reinterpret_cast<jobject>(static_cast<uintptr_t>(graphics3d)));
        if (!buffer) return;
        copy_back_buffer_to_java(env, *buffer);
        old = *buffer;
        *buffer = {};
    }
    if (old.graphics3d) env->DeleteGlobalRef(old.graphics3d);
    if (old.pixels_array) env->DeleteGlobalRef(old.pixels_array);
    std::free(old.pixels);
}

extern "C" void swv_jni_release_all_back_buffers(void)
{
    JNIEnv *env = g_current_env;
    if (!env) return;
    for (BackBuffer &buffer : g_back_buffers) {
        BackBuffer old{};
        {
            std::lock_guard<std::mutex> lock(g_back_buffer_mutex);
            if (!buffer.active) continue;
            copy_back_buffer_to_java(env, buffer);
            old = buffer;
            buffer = {};
        }
        if (old.graphics3d) env->DeleteGlobalRef(old.graphics3d);
        if (old.pixels_array) env->DeleteGlobalRef(old.pixels_array);
        std::free(old.pixels);
    }
}

SwvScopedNativeCall::SwvScopedNativeCall(JNIEnv *env, const JbRef *parameters, unsigned count)
    : previous_env_(g_current_env),
      previous_parameters_(Jbed_ParamPtr),
      previous_roots_(Jbed_nativeCallStateAdr),
      field_mark_(swv_jni_field_scope_mark()),
      local_frame_pushed_(false),
      native_mutex_locked_(false)
{
    g_native_call_mutex.lock();
    native_mutex_locked_ = true;
    g_current_env = env;
    Jbed_ParamPtr = const_cast<JbRef *>(parameters);
    Jbed_nativeCallStateAdr = g_native_roots;
    (void)count;
    if (env && env->PushLocalFrame(64) == JNI_OK)
        local_frame_pushed_ = true;
}

SwvScopedNativeCall::~SwvScopedNativeCall()
{
    swv_jni_flush_fields_from(field_mark_);
    if (local_frame_pushed_ && g_current_env)
        g_current_env->PopLocalFrame(nullptr);
    g_current_env = previous_env_;
    Jbed_ParamPtr = previous_parameters_;
    Jbed_nativeCallStateAdr = previous_roots_;
    if (native_mutex_locked_) g_native_call_mutex.unlock();
}

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved)
{
    (void)reserved;
    g_vm = vm;
    JNIEnv *env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void **>(&env), JNI_VERSION_1_6) != JNI_OK || !env) {
        g_vm = nullptr;
        return JNI_ERR;
    }
    g_current_env = env;
    if (!swvEngineInitialize() || !initialize_primitive_array_classes(env) || !swv_register_natives(env)) {
        swv_jni_release_all_back_buffers();
        release_all_handles();
        swvEngineUninitialize();
        release_field_records(env);
        release_primitive_array_classes(env);
        g_current_env = nullptr;
        g_vm = nullptr;
        return JNI_ERR;
    }
    g_current_env = nullptr;
    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT void JNICALL JNI_OnUnload(JavaVM *vm, void *reserved)
{
    (void)reserved;
    JNIEnv *env = nullptr;
    if (vm && vm->GetEnv(reinterpret_cast<void **>(&env), JNI_VERSION_1_6) == JNI_OK && env) {
        g_current_env = env;
        swv_jni_release_all_back_buffers();
        release_all_handles();
        swvEngineUninitialize();
        release_field_records(env);
        release_primitive_array_classes(env);
        g_current_env = nullptr;
    }
    g_vm = nullptr;
}
