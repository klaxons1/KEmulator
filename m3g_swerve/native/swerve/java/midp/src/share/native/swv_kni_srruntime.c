#include "swv_kni_srruntime.h"

void swvKNIGraphicsUpdateBackBufferData(JbRef *root, int load, void **pixels)
{
    swv_jni_update_back_buffer(*root, load, pixels);
}

void swvKNIGraphicsGetBackBufferData(JbRef *root, SwvBackBuffer *out)
{
    if (!out) return;
    *out = (SwvBackBuffer){0};
    if (root)
        swv_jni_get_back_buffer(*root, &out->width, &out->height, &out->stride, &out->pixels);
}

void swvKNIGraphicsSetBackBufferData(JbRef *root)
{
    swv_jni_flush_back_buffer_for_graphics3d(*root);
}
