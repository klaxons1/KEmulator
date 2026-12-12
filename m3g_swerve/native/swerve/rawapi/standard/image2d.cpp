#include "cssobjectfactory.hpp"
#include "image_class.hpp"
#include "kni_targets.h"
#include "objects.h"

static CssImage2D *image(void *handle)
{
    return static_cast<CssImage2D *>(static_cast<CssRefCount *>(handle));
}

static void dimensions(int format, int width, int height)
{
    if ((unsigned)format - SWV_IMAGE_ALPHA > SWV_IMAGE_RGBA - SWV_IMAGE_ALPHA || width <= 0 ||
        height <= 0)
        g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
}

static void publish(CssImage2D *base, void **out)
{
    CssCleanupStackManager::Pop(base);
    *out = swv_retain_handle(static_cast<CssRefCount *>(base));
    CssTrapHandler::UnTrap();
}

int image2d_create(int format, int w, int h, int size, const uint8_t *data, void **out)
{
    SWV_BEGIN_API(frame);
    dimensions(format, w, h);
    if (!data)
        g_ssThrowLeave(SWV_LEAVE_NULL_POINTER);
    auto *im = static_cast<CssImage2D *>(CssObjectFactory::CreateObject(Image2DObject));
    CssCleanupStackManager::Push(im);
    im->Construct(static_cast<CssImage2D::EssFormat>(format), w, h, size, data);
    publish(im, out);
    return 1;
}

int image2d_createPalettized(int format, int w, int h, int size, const uint8_t *data, int palette_size,
                             const uint8_t *palette, void **out)
{
    SWV_BEGIN_API(frame);
    dimensions(format, w, h);
    if (!data || !palette)
        g_ssThrowLeave(SWV_LEAVE_NULL_POINTER);
    auto *im = static_cast<CssImage2D *>(CssObjectFactory::CreateObject(Image2DObject));
    CssCleanupStackManager::Push(im);
    im->Construct(static_cast<CssImage2D::EssFormat>(format), w, h, size, data, palette_size, palette);
    publish(im, out);
    return 1;
}

int image2d_createUninitialized(int format, int w, int h, int immutable, void **out)
{
    SWV_BEGIN_API(frame);
    dimensions(format, w, h);
    auto *im = static_cast<CssImage2D *>(CssObjectFactory::CreateObject(Image2DObject));
    CssCleanupStackManager::Push(im);
    im->Construct(static_cast<CssImage2D::EssFormat>(format), w, h, immutable != 0);
    publish(im, out);
    return 1;
}

int image2d_createMutable(int format, int w, int h, void **out)
{
    return image2d_createUninitialized(format, w, h, 0, out);
}

void image2d_getFormat(void *h, int *v)
{
    *v = image(h)->GetFormat();
}

void image2d_isMutable(void *h, int *v)
{
    *v = image(h)->GetbMutable();
}

void image2d_getWidth(void *h, int *v)
{
    *v = image(h)->GetWidth();
}

void image2d_getHeight(void *h, int *v)
{
    *v = image(h)->GetHeight();
}

void image2d_getPixels(void *h, uint16_t **v)
{
    *v = static_cast<uint16_t *>(image(h)->GetpPixels());
}

void image2d_getAlpha(void *h, uint8_t **v)
{
    *v = image(h)->GetpAlpha();
}

void image2d_getPalette(void *h, uint16_t **v)
{
    *v = image(h)->GetpPalette();
}

int image2d_set(void *h, int x, int y, int w, int height, int size, const uint8_t *data)
{
    SWV_BEGIN_API(frame);
    if (x < 0 || y < 0 || w <= 0 || height <= 0)
        g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    if (!data)
        g_ssThrowLeave(SWV_LEAVE_NULL_POINTER);
    image(h)->Set(x, y, w, height, size, data);
    CssTrapHandler::UnTrap();
    return 1;
}

static unsigned image_channels(const CssImage2D *im)
{
    return static_cast<unsigned>(CssImage2D::GetcBytesPerFormat(im->GetFormat()));
}

static uint8_t expand5(unsigned value) { return static_cast<uint8_t>((value * 255u + 15u) / 31u); }
static uint8_t expand6(unsigned value) { return static_cast<uint8_t>((value * 255u + 31u) / 63u); }
static unsigned image_luminance(unsigned red, unsigned green, unsigned blue)
{
    return (19595u * red + 38470u * green + 7471u * blue) >> 16;
}

static void write_source_pixel(uint8_t *out, CssImage2D::EssFormat format, uint16_t color, uint8_t alpha)
{
    const unsigned red = expand5((color >> 11) & 31);
    const unsigned green = expand6((color >> 5) & 63);
    const unsigned blue = expand5(color & 31);
    switch (format) {
    case CssImage2D::Alpha:
        out[0] = alpha;
        break;
    case CssImage2D::Luminance:
        out[0] = static_cast<uint8_t>(image_luminance(red, green, blue));
        break;
    case CssImage2D::LuminanceAlpha:
        out[0] = static_cast<uint8_t>(image_luminance(red, green, blue));
        out[1] = alpha;
        break;
    case CssImage2D::RGB:
        out[0] = static_cast<uint8_t>(red);
        out[1] = static_cast<uint8_t>(green);
        out[2] = static_cast<uint8_t>(blue);
        break;
    case CssImage2D::RGBA:
        out[0] = static_cast<uint8_t>(red);
        out[1] = static_cast<uint8_t>(green);
        out[2] = static_cast<uint8_t>(blue);
        out[3] = alpha;
        break;
    }
}

int image2d_isPalettized(void *h)
{
    return image(h)->GetpPalette() != nullptr;
}

int image2d_getPaletteEntryCount(void *h)
{
    return image(h)->GetPaletteEntryCount();
}

int image2d_getPaletteData(void *h, int size, uint8_t *data)
{
    SWV_BEGIN_API(frame);
    CssImage2D *im = image(h);
    const int entries = im->GetPaletteEntryCount();
    const unsigned channels = image_channels(im);
    if (!im->GetpPalette()) g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    if (!data) g_ssThrowLeave(SWV_LEAVE_NULL_POINTER);
    if (size < 0 || entries < 0 || static_cast<size_t>(entries) * channels > static_cast<size_t>(size))
        g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);

    const uint16_t *colors = im->GetpPalette();
    const uint8_t *alpha = im->GetpAlpha();
    for (int i = 0; i < entries; ++i)
        write_source_pixel(data + static_cast<size_t>(i) * channels, im->GetFormat(), colors[i],
                           alpha ? alpha[i] : 255);
    CssTrapHandler::UnTrap();
    return 1;
}

int image2d_setPaletteData(void *h, int size, const uint8_t *data)
{
    SWV_BEGIN_API(frame);
    CssImage2D *im = image(h);
    const int entries = im->GetPaletteEntryCount();
    const unsigned channels = image_channels(im);
    if (!im->GetpPalette()) g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    if (!data) g_ssThrowLeave(SWV_LEAVE_NULL_POINTER);
    if (size < 0 || entries < 0 || static_cast<size_t>(entries) * channels > static_cast<size_t>(size))
        g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);

    uint16_t *colors = im->GetpPalette();
    uint8_t *alpha = im->GetpAlpha();
    for (int i = 0; i < entries; ++i) {
        uint16_t color = 0;
        uint8_t opacity = 255;
        CssImage2D::TranslatePixel(data + static_cast<size_t>(i) * channels, im->GetFormat(),
                                   &color, &opacity);
        colors[i] = color;
        if (alpha) alpha[i] = opacity;
    }
    CssTrapHandler::UnTrap();
    return 1;
}

int image2d_getPixelData(void *h, int size, uint8_t *data)
{
    SWV_BEGIN_API(frame);
    CssImage2D *im = image(h);
    const int count = im->GetWidth() * im->GetHeight();
    const unsigned channels = image_channels(im);
    if (!data) g_ssThrowLeave(SWV_LEAVE_NULL_POINTER);
    if (size < 0) g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    if (im->GetpPalette()) {
        if (static_cast<size_t>(count) > static_cast<size_t>(size))
            g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
        memcpy(data, im->GetpPixels(), static_cast<size_t>(count));
    } else {
        if (static_cast<size_t>(count) * channels > static_cast<size_t>(size))
            g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
        const auto *colors = static_cast<const uint16_t *>(im->GetpPixels());
        const uint8_t *alpha = im->GetpAlpha();
        for (int i = 0; i < count; ++i)
            write_source_pixel(data + static_cast<size_t>(i) * channels, im->GetFormat(), colors[i],
                               alpha ? alpha[i] : 255);
    }
    CssTrapHandler::UnTrap();
    return 1;
}

int image2d_setPixelData(void *h, int size, const uint8_t *data)
{
    SWV_BEGIN_API(frame);
    CssImage2D *im = image(h);
    const int count = im->GetWidth() * im->GetHeight();
    const unsigned channels = image_channels(im);
    if (!data) g_ssThrowLeave(SWV_LEAVE_NULL_POINTER);
    if (size < 0) g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    if (im->GetpPalette()) {
        if (static_cast<size_t>(count) > static_cast<size_t>(size))
            g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
        const int entries = im->GetPaletteEntryCount();
        for (int i = 0; i < count; ++i)
            if (data[i] >= entries)
                g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
        memcpy(im->GetpPixels(), data, static_cast<size_t>(count));
    } else {
        if (static_cast<size_t>(count) * channels > static_cast<size_t>(size))
            g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
        uint16_t *colors = im->GetpWritablePixels();
        uint8_t *alpha = im->GetpAlpha();
        for (int i = 0; i < count; ++i)
            CssImage2D::TranslatePixel(data + static_cast<size_t>(i) * channels, im->GetFormat(),
                                       colors + i, alpha ? alpha + i : nullptr);
    }
    CssTrapHandler::UnTrap();
    return 1;
}

int image2d_unpalettize(void *h)
{
    SWV_BEGIN_API(frame);
    image(h)->Unpalettize();
    CssTrapHandler::UnTrap();
    return 1;
}
