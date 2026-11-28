#include "FrameIngest.h"

#include <cstdio>
#include <vector>

int main() {
    const int w = 1280;
    const int h = 720;
    const size_t yv12 = lens24::Yv12BufferSizeBytes(w, h);
    if (yv12 == 0) {
        std::fprintf(stderr, "unexpected yv12 size 0\n");
        return 1;
    }

    std::vector<uint8_t> dstY(lens24::kProcessFrameWidth * lens24::kProcessFrameHeight);
    std::vector<uint8_t> dstUV(dstY.size() / 2);

    // Short buffer must be rejected (P26-002 / P10-004 guard).
    if (lens24::RotateYv12ToPortrait(nullptr, 1000, w, h, 0, dstY.data(), dstY.size(), dstUV.data(),
                                     dstUV.size())) {
        std::fprintf(stderr, "expected short buffer to fail\n");
        return 1;
    }

    std::vector<uint8_t> frame(yv12, 0);
    if (!lens24::RotateYv12ToPortrait(frame.data(), frame.size(), w, h, 0, dstY.data(), dstY.size(),
                                      dstUV.data(), dstUV.size())) {
        std::fprintf(stderr, "expected valid zero frame to succeed\n");
        return 1;
    }

    std::printf("frame_ingest_smoke ok\n");
    return 0;
}
