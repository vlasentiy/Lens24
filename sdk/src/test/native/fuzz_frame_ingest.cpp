#include "FrameIngest.h"

#include <cstdint>
#include <cstring>
#include <vector>

extern "C" int LLVMFuzzerTestOneInput(const uint8_t* data, size_t size) {
    if (size < 5) {
        return 0;
    }
    const int width = static_cast<int>(data[0]) | (static_cast<int>(data[1]) << 8);
    const int height = static_cast<int>(data[2]) | (static_cast<int>(data[3]) << 8);
    const int rotation = static_cast<int>(data[4]);
    const uint8_t* payload = data + 5;
    const size_t payloadLen = size - 5;

    std::vector<uint8_t> dstY(lens24::kProcessFrameWidth * lens24::kProcessFrameHeight);
    std::vector<uint8_t> dstUV(dstY.size() / 2);

    lens24::RotateYv12ToPortrait(payload,
                                 payloadLen,
                                 width,
                                 height,
                                 rotation,
                                 dstY.data(),
                                 dstY.size(),
                                 dstUV.data(),
                                 dstUV.size());
    return 0;
}
