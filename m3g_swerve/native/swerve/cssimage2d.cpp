#include "image_class.hpp"
#include "cssserializebufferobjectsin.hpp"

#include <climits>

namespace {
constexpr int PaletteEntries = 256;
constexpr int MinimumIndexedStorage = PaletteEntries * sizeof(uint16_t);
constexpr int ImageDimensionBits = 15;
}

int CssImage2D::GetcBytesPerFormat(EssFormat format)
{
    switch (format) {
    case LuminanceAlpha: return 2;
    case RGB: return 3;
    case RGBA: return 4;
    default: return 1;
    }
}

void CssImage2D::SetSize(int w, int h) const
{
    if (w < 0 || h < 0 || ((unsigned)w | (unsigned)h) >> ImageDimensionBits)
        g_ssThrowLeave(SWV_LEAVE_NO_MEMORY);
    width = w;
    height = h;
    AllocateStorage(0);
}

void CssImage2D::AllocateStorage(int entries) const
{
    if (entries < 0 || entries > PaletteEntries || width < 0 || height < 0)
        g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    const uint64_t count = static_cast<uint64_t>(static_cast<unsigned>(width)) *
                           static_cast<unsigned>(height);
    if (count > static_cast<uint64_t>(INT_MAX))
        g_ssThrowLeave(SWV_LEAVE_NO_MEMORY);

    const uint64_t colors = entries > 0 ? static_cast<unsigned>(entries) : count;
    palette_offset = entries > 0 ? 0 : -1;
    pixels_offset = entries > 0 ? 2 * entries : 0;
    uint64_t size = entries > 0 ? 2u * static_cast<unsigned>(entries) + count : 2u * count;
    const bool has_alpha = format == Alpha || format == LuminanceAlpha || format == RGBA;
    if (size > static_cast<uint64_t>(INT_MAX))
        g_ssThrowLeave(SWV_LEAVE_NO_MEMORY);
    alpha_offset = has_alpha ? static_cast<int>(size) : -1;
    if (has_alpha)
        size += colors;
    if (entries > 0 && size < MinimumIndexedStorage)
        size = MinimumIndexedStorage;
    if (size > static_cast<uint64_t>(INT_MAX))
        g_ssThrowLeave(SWV_LEAVE_NO_MEMORY);

    storage.SetSize(static_cast<int>(size));
    palette_entries = entries;
    if (colors && (is_mutable || format == Alpha))
        memset(storage.data, 255, static_cast<size_t>(2u * colors));
    if (is_mutable && has_alpha && colors)
        memset(GetpAlpha(), 255, static_cast<size_t>(colors));
}

void CssImage2D::TranslatePixel(const uint8_t *data, EssFormat format, uint16_t *rgb, uint8_t *alpha)
{
    switch (format) {
    case Alpha:
        *alpha = data[0];
        break;
    case Luminance:
    case LuminanceAlpha:
        *rgb = static_cast<uint16_t>(((data[0] >> 3) << 11) | ((data[0] >> 2) << 5) | (data[0] >> 3));
        if (format == LuminanceAlpha) *alpha = data[1];
        break;
    case RGB:
    case RGBA:
        *rgb = static_cast<uint16_t>(((data[0] >> 3) << 11) | ((data[1] >> 2) << 5) | (data[2] >> 3));
        if (format == RGBA) *alpha = data[3];
        break;
    }
}

void CssImage2D::ReadPixel(CssSerializeBufferObjectsIn &reader, EssFormat format, uint16_t *rgb, uint8_t *alpha)
{
    uint8_t data[4], *dest = data;
    switch (GetcBytesPerFormat(format)) {
    case 4: *dest++ = reader.ReadByte(); [[fallthrough]];
    case 3: *dest++ = reader.ReadByte(); [[fallthrough]];
    case 2: *dest++ = reader.ReadByte(); [[fallthrough]];
    case 1: *dest = reader.ReadByte();
    }
    TranslatePixel(data, format, rgb, alpha);
}

void CssImage2D::unpackRow(uint16_t *rgb, uint8_t *alpha, int count, const uint8_t *data)
{
    int channels = GetcBytesPerFormat(format);
    for (int i = 0; i < count; ++i)
        TranslatePixel(data + (size_t)channels * i, format, rgb + i, alpha ? alpha + i : NULL);
}

void CssImage2D::Construct(EssFormat image_format, int w, int h, int size, const uint8_t *data)
{
    if (((unsigned)w | (unsigned)h) >> ImageDimensionBits) g_ssThrowLeave(SWV_LEAVE_NO_MEMORY);
    if (image_format < Alpha || image_format > RGBA || size < 0 || !data)
        g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    const uint64_t count = static_cast<uint64_t>(static_cast<unsigned>(w)) *
                           static_cast<unsigned>(h);
    const uint64_t required = count * static_cast<unsigned>(GetcBytesPerFormat(image_format));
    if (required > static_cast<uint64_t>(size))
        g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    width = w;
    height = h;
    format = image_format;
    is_mutable = false;
    AllocateStorage(0);
    unpackRow(GetpWritablePixels(), GetpAlpha(), static_cast<int>(count), data);
}

void CssImage2D::Construct(EssFormat image_format, int w, int h, int size, const uint8_t *data,
                           int palette_size, const uint8_t *palette)
{
    if (((unsigned)w | (unsigned)h) >> ImageDimensionBits) g_ssThrowLeave(SWV_LEAVE_NO_MEMORY);
    if (image_format < Alpha || image_format > RGBA || size < 0 || !data || !palette)
        g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    const int channels = GetcBytesPerFormat(image_format);
    const uint64_t count = static_cast<uint64_t>(static_cast<unsigned>(w)) *
                           static_cast<unsigned>(h);
    if (static_cast<uint64_t>(size) < count || palette_size <= 0 ||
        palette_size > PaletteEntries * channels || palette_size % channels)
        g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    const int entries = palette_size / channels;
    for (uint64_t i = 0; i < count; ++i)
        if (data[i] >= entries)
            g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    width = w;
    height = h;
    format = image_format;
    is_mutable = false;
    AllocateStorage(entries);
    memcpy(GetpPixels(), data, static_cast<size_t>(count));
    unpackRow(GetpPalette(), GetpAlpha(), entries, palette);
}

void CssImage2D::Construct(EssFormat image_format, int w, int h, bool immutable)
{
    if (((unsigned)w | (unsigned)h) >> ImageDimensionBits) g_ssThrowLeave(SWV_LEAVE_NO_MEMORY);
    if (image_format < Alpha || image_format > RGBA)
        g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    width = w;
    height = h;
    format = image_format;
    is_mutable = !immutable;
    AllocateStorage(0);
}

void CssImage2D::Set(int x, int y, int w, int h, int size, const uint8_t *data)
{
    const int channels = GetcBytesPerFormat(format);
    const uint64_t required = static_cast<uint64_t>(static_cast<unsigned>(w)) *
                              static_cast<unsigned>(h) * static_cast<unsigned>(channels);
    if (x < 0 || y < 0 || w <= 0 || h <= 0 || size < 0 || !data ||
        static_cast<uint64_t>(static_cast<unsigned>(x)) + static_cast<unsigned>(w) >
            static_cast<unsigned>(width) ||
        static_cast<uint64_t>(static_cast<unsigned>(y)) + static_cast<unsigned>(h) >
            static_cast<unsigned>(height) || required > static_cast<uint64_t>(size))
        g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
    if (!is_mutable)
        g_ssThrowLeave(SWV_LEAVE_INVALID_STATE);
    uint16_t *rgb = GetpWritablePixels();
    uint8_t *alpha = GetpAlpha();
    for (int i = 0; i < h; ++i) {
        int at = (y + i) * width + x;
        unpackRow(rgb + at, alpha ? alpha + at : NULL, w, data);
        data += static_cast<size_t>(w) * static_cast<unsigned>(channels);
    }
}

void CssImage2D::Unpalettize()
{
    const auto *indices = static_cast<const uint8_t *>(GetpPixels());
    if (!GetpPalette()) return;
    const int count = width * height;
    const int entries = palette_entries;
    const auto *colors = GetpPalette();
    const auto *palette_alpha = GetpAlpha();
    const bool has_alpha = palette_alpha != nullptr;
    if (entries <= 0 || !indices || !colors)
        g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);

    const uint64_t pixel_bytes = static_cast<uint64_t>(static_cast<unsigned>(count)) * sizeof(uint16_t);
    const uint64_t alpha_bytes = has_alpha ? static_cast<unsigned>(count) : 0;
    const uint64_t total_bytes = pixel_bytes + alpha_bytes;
    if (total_bytes > static_cast<uint64_t>(INT_MAX))
        g_ssThrowLeave(SWV_LEAVE_NO_MEMORY);

    auto *replacement = static_cast<uint8_t *>(swvAllocate(static_cast<size_t>(total_bytes)));
    if (!replacement) g_ssThrowLeave(SWV_LEAVE_NO_MEMORY);
    auto *pixels = reinterpret_cast<uint16_t *>(replacement);
    auto *alpha = has_alpha ? replacement + pixel_bytes : nullptr;
    for (int i = 0; i < count; ++i) {
        const unsigned index = indices[i];
        if (index >= static_cast<unsigned>(entries)) {
            swvFree(replacement);
            g_ssThrowLeave(SWV_LEAVE_INVALID_PARAMETER);
        }
        pixels[i] = colors[index];
        if (alpha) alpha[i] = palette_alpha[index];
    }

    void *old_storage = storage.data;
    storage.data = replacement;
    storage.size = static_cast<int>(total_bytes);
    storage.capacity = static_cast<int>(total_bytes);
    palette_offset = -1;
    pixels_offset = 0;
    alpha_offset = has_alpha ? static_cast<int>(pixel_bytes) : -1;
    palette_entries = 0;
    swvFree(old_storage);
}

void CssImage2D::SerializeIn(CssSerializeBufferObjectsIn &reader)
{
    CssObject3D::SerializeIn(reader);
    auto image_format = static_cast<EssFormat>(reader.ReadEnum(SWV_IMAGE_NONE, SWV_IMAGE_RGBA + 1));
    is_mutable = reader.ReadBool();
    unsigned w = reader.ReadUInt(), h = reader.ReadUInt();
    if (!w || !h)
        g_ssThrowLeave(SWV_LEAVE_CORRUPT_FILE);
    if ((w | h) >> ImageDimensionBits)
        g_ssThrowLeave(SWV_LEAVE_NO_MEMORY);
    height = h;
    width = w;
    format = image_format;
    if (is_mutable) {
        AllocateStorage(0);
        return;
    }

    const unsigned pixel_count = w * h;
    const unsigned channels = static_cast<unsigned>(GetcBytesPerFormat(format));
    unsigned bytes = static_cast<unsigned>(reader.ReadCount(1));
    // The ARM reader reuses one RGB word. Alpha-only images use white RGB.
    uint16_t color = format == Alpha ? UINT16_MAX : 0;
    uint8_t opacity = 0;
    if (bytes) {
        if (bytes % channels || bytes > PaletteEntries * channels)
            g_ssThrowLeave(SWV_LEAVE_CORRUPT_FILE);
        const unsigned entries = bytes / channels;
        AllocateStorage(static_cast<int>(entries));
        auto *palette = GetpPalette();
        auto *palette_alpha = GetpAlpha();
        for (unsigned i = 0; i < entries; ++i) {
            ReadPixel(reader, format, &color, &opacity);
            palette[i] = color;
            if (palette_alpha)
                palette_alpha[i] = opacity;
        }

        bytes = static_cast<unsigned>(reader.ReadCount(1));
        if (bytes < pixel_count)
            g_ssThrowLeave(SWV_LEAVE_CORRUPT_FILE);
        auto *indices = static_cast<uint8_t *>(GetpPixels());
        for (unsigned i = 0; i < bytes; ++i) {
            const uint8_t index = reader.ReadByte();
            if (i < pixel_count) {
                if (index >= entries)
                    g_ssThrowLeave(SWV_LEAVE_CORRUPT_FILE);
                indices[i] = index;
            }
        }
    } else {
        bytes = static_cast<unsigned>(reader.ReadCount(1));
        const uint64_t required = static_cast<uint64_t>(pixel_count) * channels;
        if (bytes % channels || static_cast<uint64_t>(bytes) < required)
            g_ssThrowLeave(SWV_LEAVE_CORRUPT_FILE);
        AllocateStorage(0);
        auto *pixels = GetpWritablePixels();
        auto *alpha = GetpAlpha();
        for (unsigned i = 0; i < bytes; i += channels) {
            ReadPixel(reader, format, &color, &opacity);
            const unsigned pixel_index = i / channels;
            if (pixel_index < pixel_count) {
                pixels[pixel_index] = color;
                if (alpha)
                    alpha[pixel_index] = opacity;
            }
        }
    }
}

void CssImage2D::CloneHelper(const CssImage2D &source)
{
    CssObject3D::CloneHelper(source);
    format = source.format;
    is_mutable = source.is_mutable;
    width = source.width;
    height = source.height;
    storage = source.storage;
    palette_offset = source.palette_offset;
    pixels_offset = source.pixels_offset;
    alpha_offset = source.alpha_offset;
    palette_entries = source.palette_entries;
}

CssObject3D *CssImage2D::Clone() const
{
    CssHeapPtr<CssImage2D> copy(static_cast<CssImage2D *>(FactoryCreate()));
    copy->CloneHelper(*this);
    return copy.release();
}
