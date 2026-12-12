#include "kni_fields.h"
#include "engine.h"
#include "platform.h"
#include "loader.h"
#include <limits.h>

static FieldId handle_field[swvBaseClassFIDs_Max];
static FieldId xot, xot_length, tmp_xot, clean_peer_table;

int swvEngineInitialize(void) { return swvGetGlobalDataPointer() || engine_initialize() == 1; }
void swvEngineUninitialize(void) { if (swvGetGlobalDataPointer()) engine_uninitialize(); }
int SWV_Engine_getHandleSize(void) { return 0; }
int SWV_Engine_initialize(void) { return swvEngineInitialize(); }
static swvEngineVersion engine_version(void)
{
    swvEngineVersion version;
    engine_getVersion(&version);
    return version;
}

int SWV_Engine_getVersionMajor(void) { return engine_version().m_Major; }
int SWV_Engine_getVersionMinor(void) { return engine_version().m_Minor; }
int SWV_Engine_getRevisionMajor(void) { return engine_version().m_RevisionMajor; }
int SWV_Engine_getRevisionMinor(void) { return engine_version().m_RevisionMinor; }
int SWV_Engine_getBranchNumber(void) { return engine_version().m_Branch; }

int SWV_Engine_getHandleType(void)
{
    /* Java Engine's peer-factory indices include CompressedImage2D at index 6. */
    static const uint8_t java_peer_type[] = {
        0, 1, 2, 3, 4, 5, 7, 8, 9, 10, 11, 12, 13, 14,
        15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28
    };
    void *handle = SWV_ResolveHandle((uint32_t)Jbed_ParamPtr[1]);
    int type = EngineNodeType_Unknown;
    if (!handle) return 30; /* Engine.UNKNOWN */
    engine_getHandleType(handle, &type);
    if ((unsigned)type >= sizeof(java_peer_type)) return 30;
    return java_peer_type[type];
}
void SWV_Engine_releaseHandle(void) { SWV_ReleaseHandle((uint32_t)Jbed_ParamPtr[1]); }

static int throw_error(int code)
{
    static const char *const classes[] = {
        NULL, "java/lang/RuntimeException", "java/lang/OutOfMemoryError",
        "java/lang/ArithmeticException", "java/lang/RuntimeException", "java/lang/ArithmeticException",
        "java/lang/ArithmeticException", "java/lang/ArithmeticException", "java/lang/IndexOutOfBoundsException",
        "java/io/IOException", "java/io/IOException", "java/io/IOException", "java/io/IOException",
        "java/io/IOException", "java/lang/IllegalStateException", "java/lang/IllegalArgumentException",
        "java/lang/NullPointerException"
    };
    if (code <= 0 || (unsigned)code >= sizeof classes / sizeof *classes) return code;
    int rc = JbedKNI_ThrowNew(classes[code], JbedKNI_NewUtfString("", 0));
    if (rc == -1) JbedKNI_FatalError("Failed to throw exception");
    return rc + 1;
}
int ThrowSwerveAPIException(void)
{
    int code;
    engine_getLastError(&code);
    return throw_error(code);
}
void *SWV_Constructor_HandleReturn(int (*fn)(void **))
{
    void *handle = NULL;
    if (!fn(&handle)) ThrowSwerveAPIException();
    return handle;
}

void SWV_Engine_cacheFID(void)
{
    JbRef root = 0;
    void **saved = kni_push_roots(&root, 1);
    root = JbedKNI_VerifyObject(Jbed_ParamPtr[1], 'o');
    unsigned index = Jbed_ParamPtr[2];
    if (index < sizeof handle_field / sizeof *handle_field)
        handle_field[index] = find_field(root, "swerveHandle", "I", 0);
    Jbed_nativeCallStateAdr = saved;
}
void *SWV_GetSwerveHandleFromPeer(JbRef *root, swvBaseClassFIDs cls)
{
    if (!*root || (unsigned)cls >= sizeof handle_field / sizeof *handle_field) return NULL;
    uint32_t *word = JbedKNI_VerifyField(*root, handle_field[cls], KNI_FIELD_INT, 0);
    return SWV_ResolveHandle(*word);
}
int SWV_UnSafeMethod_Handle(int (*fn)(void *, void *), swvBaseClassFIDs cls, swvBaseClassFIDs arg_cls)
{
    JbRef roots[2] = {0};
    void **saved = kni_push_roots(roots, 2);
    void *self = kni_peer(&roots[0], 0, cls);
    void *other = kni_peer(&roots[1], 1, arg_cls);
    int rc = fn(self, other);
    if (!rc) rc = ThrowSwerveAPIException();
    Jbed_nativeCallStateAdr = saved;
    return rc;
}
void SWV_UnSafeSetter_Handle(int (*fn)(void *, void *), swvBaseClassFIDs cls, swvBaseClassFIDs arg_cls)
{
    SWV_UnSafeMethod_Handle(fn, cls, arg_cls);
}
void SWV_Setter_Handle(void (*fn)(void *, void *), swvBaseClassFIDs cls, swvBaseClassFIDs arg_cls)
{
    JbRef roots[2] = {0};
    void **saved = kni_push_roots(roots, 2);
    void *self = kni_peer(&roots[0], 0, cls);
    void *other = kni_peer(&roots[1], 1, arg_cls);
    fn(self, other);
    Jbed_nativeCallStateAdr = saved;
}
void *SWV_Getter_Handle(void (*fn)(void *, void **), swvBaseClassFIDs cls)
{
    void *result = NULL;
    JbRef root = 0;
    void **saved = kni_push_roots(&root, 1);
    fn(kni_peer(&root, 0, cls), &result);
    Jbed_nativeCallStateAdr = saved;
    return result;
}
int SWV_Getter_Integer(void (*fn)(void *, int *), swvBaseClassFIDs cls)
{
    int result;
    JbRef root = 0;
    void **saved = kni_push_roots(&root, 1);
    fn(kni_peer(&root, 0, cls), &result);
    Jbed_nativeCallStateAdr = saved;
    return result;
}
int SWV_Getter_Boolean(void (*fn)(void *, int *), swvBaseClassFIDs cls) { return !!SWV_Getter_Integer(fn, cls); }
uint32_t SWV_Getter_Float(void (*fn)(void *, float *), swvBaseClassFIDs cls)
{
    float result;
    JbRef root = 0;
    void **saved = kni_push_roots(&root, 1);
    fn(kni_peer(&root, 0, cls), &result);
    Jbed_nativeCallStateAdr = saved;
    return kni_float_result(result);
}
void SWV_Setter_Integer(void (*fn)(void *, int), swvBaseClassFIDs cls)
{
    JbRef root = 0;
    void **saved = kni_push_roots(&root, 1);
    void *self = kni_peer(&root, 0, cls);
    fn(self, (int)Jbed_ParamPtr[1]);
    Jbed_nativeCallStateAdr = saved;
}
void SWV_Setter_Boolean(void (*fn)(void *, int), swvBaseClassFIDs cls)
{
    JbRef root = 0;
    void **saved = kni_push_roots(&root, 1);
    void *self = kni_peer(&root, 0, cls);
    fn(self, (uint8_t)Jbed_ParamPtr[1] != 0);
    Jbed_nativeCallStateAdr = saved;
}
void SWV_UnSafeSetter_Integer(int (*fn)(void *, int), swvBaseClassFIDs cls)
{
    JbRef root = 0;
    void **saved = kni_push_roots(&root, 1);
    void *self = kni_peer(&root, 0, cls);
    if (!fn(self, (int)Jbed_ParamPtr[1])) ThrowSwerveAPIException();
    Jbed_nativeCallStateAdr = saved;
}
void SWV_UnSafeSetter_Float(int (*fn)(void *, float), swvBaseClassFIDs cls)
{
    JbRef root = 0;
    void **saved = kni_push_roots(&root, 1);
    void *self = kni_peer(&root, 0, cls);
    if (!fn(self, kni_float(1))) ThrowSwerveAPIException();
    Jbed_nativeCallStateAdr = saved;
}

void SWV_Finalize(swvBaseClassFIDs cls)
{
    JbRef roots[3] = {0};
    void **saved = kni_push_roots(roots, 1);
    roots[0] = JbedKNI_VerifyObject(Jbed_ParamPtr[0], 'O');
    if (roots[0] && (unsigned)cls < sizeof handle_field / sizeof *handle_field) {
        uint32_t *token = JbedKNI_VerifyField(roots[0], handle_field[cls], KNI_FIELD_INT, 0);
        if (*token) {
            SWV_ReleaseHandle(*token);
            *token = 0;
        }
    }
    roots[0] = 0;
    kni_push_roots(roots + 1, 2);
    roots[0] = JbedKNI_LookupClass("javax/microedition/m3g/Engine");
    if (!xot) {
        xot = find_field(roots[0], "XOT", "[Ljavax/microedition/m3g/Object3D;", 8);
        xot_length = find_field(roots[0], "XOTlength", "I", 8);
        tmp_xot = find_field(roots[0], "tmpXOT", "[Ljavax/microedition/m3g/Object3D;", 8);
        clean_peer_table = find_field(roots[0], "cleanPeerTable", "Z", 8);
    }
    *(uint8_t *)JbedKNI_VerifyField(0, clean_peer_table, KNI_FIELD_BOOLEAN, 0) = 1;
    if (!*(JbRef *)JbedKNI_VerifyField(0, tmp_xot, KNI_FIELD_REFERENCE, 0)) {
        int original = *(int *)JbedKNI_VerifyField(0, xot_length, KNI_FIELD_INT, 0), length = original;
        roots[1] = *(JbRef *)JbedKNI_VerifyField(0, xot, KNI_FIELD_REFERENCE, 0);
        for (int i = 0; i < length;) {
            roots[2] = JbedKNI_VerifyArray(roots[1], i, 2, 0);
            void *peer = SWV_GetSwerveHandleFromPeer(&roots[2], swvBaseClassFIDs_Object3D);
            int count = 0;
            if (peer) engine_getRefCount(peer, &count);
            if (count != 1) {
                JbedKNI_DeleteLocalRef(roots[2]);
                roots[2] = 0;
                ++i;
                continue;
            }
            JbedKNI_DeleteLocalRef(roots[2]);
            roots[2] = 0;
            if (--length > i) {
                roots[2] = JbedKNI_VerifyArray(roots[1], length, 2, 0);
                JbedKNI_VerifyArraySetObj(roots[1], i, 2, roots[2]);
                JbedKNI_DeleteLocalRef(roots[2]);
                roots[2] = 0;
            }
            JbedKNI_VerifyArraySetObj(roots[1], length, 2, 0);
        }
        if (length < original) *(int *)JbedKNI_VerifyField(0, xot_length, KNI_FIELD_INT, 0) = length;
    }
    Jbed_nativeCallStateAdr = saved;
}

int SWV_GetArrayBytes(JbRef *root, unsigned element_size, unsigned limit, void **bytes, unsigned *count)
{
    *bytes = NULL;
    *count = 0;
    if (!*root) return 1;
    JbedKNI_VerifyObject(*root, 'A');
    unsigned n = JbedKNI_GetArrayLength(*root);
    *count = n < limit ? n : limit;
    if (element_size && *count <= UINT_MAX / element_size) {
        unsigned size = *count * element_size;
        *bytes = swvAllocate(size ? size : 1);
        if (*bytes) {
            JbedKNI_VerifyArrayCopy(*root, 0, size, *bytes, 0);
            return 1;
        }
    }
    JbRef message = JbedKNI_NewUtfString("SWV_GetArrayBytes", 0);
    if (JbedKNI_ThrowNew("java/lang/OutOfMemoryError", message) == -1)
        JbedKNI_FatalError("Failed to throw out of memory error");
    return 0;
}

int SWV_GetHandleArray(JbRef *root, void ***handles, unsigned *count)
{
    *handles = NULL;
    *count = 0;
    if (!*root) return 1;
    JbedKNI_VerifyObject(*root, 'A');
    unsigned n = JbedKNI_GetArrayLength(*root);
    if (n > UINT_MAX / sizeof(uint32_t) || n > UINT_MAX / sizeof(void *)) goto out_of_memory;

    uint32_t *tokens = n ? swvAllocate((size_t)n * sizeof(*tokens)) : NULL;
    void **native_handles = n ? swvAllocate((size_t)n * sizeof(*native_handles)) : NULL;
    if (n && (!tokens || !native_handles)) {
        swvFree(tokens);
        swvFree(native_handles);
        goto out_of_memory;
    }
    if (n) {
        JbedKNI_VerifyArrayCopy(*root, 0, n * sizeof(*tokens), tokens, 0);
        for (unsigned i = 0; i < n; ++i)
            native_handles[i] = SWV_ResolveHandle(tokens[i]);
    }
    swvFree(tokens);
    *handles = native_handles;
    *count = n;
    return 1;

out_of_memory:
    if (JbedKNI_ThrowNew("java/lang/OutOfMemoryError", JbedKNI_NewUtfString("SWV_GetHandleArray", 0)) == -1)
        JbedKNI_FatalError("Failed to throw out of memory error");
    return 0;
}

void SWV_SetHandleArray(JbRef *root, void *const *handles, unsigned count)
{
    if (!*root || !count) return;
    if (count > UINT_MAX / sizeof(uint32_t)) {
        JbedKNI_ThrowNew("java/lang/OutOfMemoryError", JbedKNI_NewUtfString("SWV_SetHandleArray", 0));
        return;
    }
    uint32_t *tokens = swvAllocate((size_t)count * sizeof(*tokens));
    if (!tokens) {
        JbedKNI_ThrowNew("java/lang/OutOfMemoryError", JbedKNI_NewUtfString("SWV_SetHandleArray", 0));
        return;
    }
    for (unsigned i = 0; i < count; ++i)
        tokens[i] = SWV_RegisterHandle(handles[i]);
    JbedKNI_VerifyArrayCopy(*root, 0, count * sizeof(*tokens), tokens, 1);
    swvFree(tokens);
}

void SWV_FreeArrayBytes(JbRef *root, void *bytes)
{
    (void)root;
    swvFree(bytes);
}
void SWV_SetArrayBytes(JbRef *root, unsigned element_size, void *bytes, unsigned count)
{
    if (!element_size || count > UINT_MAX / element_size) {
        JbedKNI_ThrowNew("java/lang/IllegalArgumentException", JbedKNI_NewUtfString("array byte count overflow", 0));
        return;
    }
    JbedKNI_VerifyArrayCopy(*root, 0, element_size * count, bytes, 1);
}
void SWV_RestoreArrayBytes(JbRef *root, unsigned element_size, void *bytes, unsigned count)
{
    SWV_SetArrayBytes(root, element_size, bytes, count);
}

void *SWV_Image2D_createPNG(void)
{
    JbRef root = 0;
    void **saved = kni_push_roots(&root, 1);
    root = JbedKNI_VerifyObject(Jbed_ParamPtr[1], 'o');
    void *image = NULL, *bytes = NULL;
    unsigned n = 0;
    if (SWV_GetArrayBytes(&root, 1, UINT_MAX, &bytes, &n)) {
        unsigned offset = Jbed_ParamPtr[2], length = Jbed_ParamPtr[3];
        if (!bytes || offset > n || length > n - offset || length > INT_MAX ||
            !swvPNGLoadBuffer(length, (uint8_t *)bytes + offset, &image)) {
            int code;
            engine_getLastError(&code);
            throw_error(code ? code : 12);
        }
    }
    SWV_FreeArrayBytes(&root, bytes);
    Jbed_nativeCallStateAdr = saved;
    return image;
}
