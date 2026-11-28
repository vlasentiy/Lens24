#include "FrameIngest.h"

#include "libyuv/rotate.h"

#include <limits>

namespace lens24 {

size_t Yv12BufferSizeBytes(int width, int height) {
    if (width <= 0 || height <= 0) {
        return 0;
    }
    const int64_t wh = static_cast<int64_t>(width) * static_cast<int64_t>(height);
    if (wh <= 0 || wh > std::numeric_limits<size_t>::max() / 3) {
        return 0;
    }
    const int64_t yv12 = wh + wh / 2;
    if (yv12 <= 0 || yv12 > static_cast<int64_t>(std::numeric_limits<size_t>::max())) {
        return 0;
    }
    return static_cast<size_t>(yv12);
}

bool RotateYv12ToPortrait(const uint8_t* src,
                          size_t srcLen,
                          int srcWidth,
                          int srcHeight,
                          int rotationMode,
                          uint8_t* dstY,
                          size_t dstYLen,
                          uint8_t* dstUV,
                          size_t dstUVLen) {
    if (src == nullptr || dstY == nullptr || dstUV == nullptr) {
        return false;
    }
    const size_t needed = Yv12BufferSizeBytes(srcWidth, srcHeight);
    if (needed == 0 || srcLen < needed) {
        return false;
    }
    if (rotationMode != 0 && rotationMode != 90 && rotationMode != 180 && rotationMode != 270) {
        return false;
    }

    const size_t dstWidth = static_cast<size_t>(kProcessFrameWidth);
    const size_t dstHeight = static_cast<size_t>(kProcessFrameHeight);
    const size_t dstWh = dstWidth * dstHeight;
    if (dstYLen < dstWh || dstUVLen < dstWh / 2) {
        return false;
    }

    const size_t srcWh = static_cast<size_t>(srcWidth) * static_cast<size_t>(srcHeight);
    libyuv::I420Rotate(src,
                       srcWidth,
                       &src[srcWh],
                       srcWidth / 2,
                       &src[srcWh + srcWh / 4],
                       srcWidth / 2,
                       dstY,
                       static_cast<int>(dstWidth),
                       &dstUV[dstWh / 4],
                       static_cast<int>(dstWidth / 2),
                       dstUV,
                       static_cast<int>(dstWidth / 2),
                       srcWidth,
                       srcHeight,
                       static_cast<libyuv::RotationMode>(rotationMode));
    return true;
}

}  // namespace lens24
