#pragma once

#include <cstddef>
#include <cstdint>

namespace lens24 {

constexpr int kProcessFrameWidth = 720;
constexpr int kProcessFrameHeight = 1280;

/** Size in bytes of a YV12 buffer for the given dimensions, or 0 if invalid. */
size_t Yv12BufferSizeBytes(int width, int height);

/**
 * Validates input, rotates YV12 to portrait Y'UV420p in fixed 720×1280 buffers.
 * @param rotationMode libyuv::RotationMode (0–3 for 0/90/180/270).
 * @return false if dimensions, buffer length, rotation, or destination capacity invalid.
 */
bool RotateYv12ToPortrait(const uint8_t* src,
                          size_t srcLen,
                          int srcWidth,
                          int srcHeight,
                          int rotationMode,
                          uint8_t* dstY,
                          size_t dstYLen,
                          uint8_t* dstUV,
                          size_t dstUVLen);

}  // namespace lens24
