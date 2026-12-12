#include "kni.h"
#include "kni_targets.h"
#include "image2d.h"
#include "loader.h"

void M3G_ENTRY(Object3D_finalize)(void)
{
    SWV_Finalize(swvBaseClassFIDs_Object3D);
}

void M3G_ENTRY(Helpers_bindTarget)(void)
{
    KNI_ROOTS(2);
    void *graphics3d = kni_peer(&roots[0], 1, swvBaseClassFIDs_Graphics3D);
    int width = (int)Jbed_ParamPtr[2];
    int height = (int)Jbed_ParamPtr[3];
    roots[1] = JbedKNI_VerifyObject(Jbed_ParamPtr[4], 'A');
    int x = (int)Jbed_ParamPtr[5];
    int y = (int)Jbed_ParamPtr[6];
    int crop_width = (int)Jbed_ParamPtr[7];
    int crop_height = (int)Jbed_ParamPtr[8];
    void *pixels = NULL;
    if (swv_jni_bind_back_buffer(roots[0], roots[1], width, height, x, y,
                                 crop_width, crop_height, &pixels) &&
        !graphics3d_setCroppedBackBufferData(graphics3d, width, height, width * 2,
                                             pixels, x, y, crop_width, crop_height))
        ThrowSwerveAPIException();
    Jbed_nativeCallStateAdr = saved_roots;
}

void M3G_ENTRY(Helpers_releaseTargetNative)(void)
{
    JbRef root = JbedKNI_VerifyObject(Jbed_ParamPtr[1], 'o');
    void **saved = kni_push_roots(&root, 1);
    swv_jni_release_back_buffer(root);
    Jbed_nativeCallStateAdr = saved;
}

uint32_t M3G_ENTRY(Image2D_isPalettized)(void)
{
    KNI_ROOTS(1);
    void *self = kni_peer(&roots[0], 0, swvBaseClassFIDs_Object3D);
    int result = image2d_isPalettized(self);
    Jbed_nativeCallStateAdr = saved_roots;
    return (uint32_t)!!result;
}

void M3G_ENTRY(Image2D_getPalette)(void)
{
    KNI_ROOTS(2);
    void *self = kni_peer(&roots[0], 0, swvBaseClassFIDs_Object3D);
    roots[1] = JbedKNI_VerifyObject(Jbed_ParamPtr[1], 'A');
    KniArray palette = {0};
    int ready = SWV_GetArrayBytes(&roots[1], 1, UINT32_MAX, &palette.data, &palette.count);
    if (ready && !image2d_getPaletteData(self, (int)palette.count, palette.data))
        ThrowSwerveAPIException();
    if (ready) copy_back(&roots[1], 1, &palette);
    SWV_FreeArrayBytes(&roots[1], palette.data);
    Jbed_nativeCallStateAdr = saved_roots;
}

void M3G_ENTRY(Image2D_setPalette)(void)
{
    KNI_ROOTS(2);
    void *self = kni_peer(&roots[0], 0, swvBaseClassFIDs_Object3D);
    roots[1] = JbedKNI_VerifyObject(Jbed_ParamPtr[1], 'A');
    KniArray palette = {0};
    int ready = SWV_GetArrayBytes(&roots[1], 1, UINT32_MAX, &palette.data, &palette.count);
    if (ready && !image2d_setPaletteData(self, (int)palette.count, palette.data))
        ThrowSwerveAPIException();
    SWV_FreeArrayBytes(&roots[1], palette.data);
    Jbed_nativeCallStateAdr = saved_roots;
}

void M3G_ENTRY(Image2D_getPixels)(void)
{
    KNI_ROOTS(2);
    void *self = kni_peer(&roots[0], 0, swvBaseClassFIDs_Object3D);
    roots[1] = JbedKNI_VerifyObject(Jbed_ParamPtr[1], 'A');
    KniArray pixels = {0};
    int ready = SWV_GetArrayBytes(&roots[1], 1, UINT32_MAX, &pixels.data, &pixels.count);
    if (ready && !image2d_getPixelData(self, (int)pixels.count, pixels.data))
        ThrowSwerveAPIException();
    if (ready) copy_back(&roots[1], 1, &pixels);
    SWV_FreeArrayBytes(&roots[1], pixels.data);
    Jbed_nativeCallStateAdr = saved_roots;
}

void M3G_ENTRY(Image2D_setPixels)(void)
{
    KNI_ROOTS(2);
    void *self = kni_peer(&roots[0], 0, swvBaseClassFIDs_Object3D);
    roots[1] = JbedKNI_VerifyObject(Jbed_ParamPtr[1], 'A');
    KniArray pixels = {0};
    int ready = SWV_GetArrayBytes(&roots[1], 1, UINT32_MAX, &pixels.data, &pixels.count);
    if (ready && !image2d_setPixelData(self, (int)pixels.count, pixels.data))
        ThrowSwerveAPIException();
    SWV_FreeArrayBytes(&roots[1], pixels.data);
    Jbed_nativeCallStateAdr = saved_roots;
}

void M3G_ENTRY(Image2D_unpalettize)(void)
{
    KNI_ROOTS(1);
    void *self = kni_peer(&roots[0], 0, swvBaseClassFIDs_Object3D);
    if (!image2d_unpalettize(self)) ThrowSwerveAPIException();
    Jbed_nativeCallStateAdr = saved_roots;
}

uint32_t M3G_ENTRY(Image2D_qonvertATITCImpl)(void)
{
    (void)Jbed_ParamPtr;
    return 0;
}

uint32_t M3G_ENTRY(Loader_getAuthoringField)(void)
{
    KNI_ROOTS(2);
    int result = 0;
    void *self = kni_peer(&roots[0], 0, swvBaseClassFIDs_Loader);
    roots[1] = JbedKNI_VerifyObject(Jbed_ParamPtr[1], 'A');
    KniArray field = {0};
    int ready = SWV_GetArrayBytes(&roots[1], 1, UINT32_MAX, &field.data, &field.count);
    if (ready) {
        loader_getAuthoringField(self, field.count, field.data, &result);
        if (field.data) copy_back(&roots[1], 1, &field);
    }
    SWV_FreeArrayBytes(&roots[1], field.data);
    Jbed_nativeCallStateAdr = saved_roots;
    return (uint32_t)result;
}
