
#ifndef FrameStorage_h
#define FrameStorage_h

#include "IFrameStorage.h"

class CFrameStorage : public IFrameStorage
{
    
public:
    CFrameStorage();
    
    virtual ~CFrameStorage();
    
public:
    virtual bool SetBufferSizes(size_t bufferSizeY, size_t bufferSizeUV);
    virtual bool SetRawFrame(const Mat& rawFrame, const vector<ParametricLine>& edges, Lens24Orientation orientation);
    
    virtual bool NormalizeMatrix(const Mat& matrix, const vector<ParametricLine>& edges, Mat& resultMatrix);
    
    virtual void SetRawY(const void* rawY, const void* rawUV, const vector<ParametricLine>& edges, Lens24Orientation orientation);
    
    virtual bool GetCurrentFrame(Mat& mat);
    virtual void PopFrame();
    virtual const void* GetUVMat();
    virtual const void* GetYMat();
    virtual const vector<ParametricLine> GetEdges();
    virtual const Lens24Orientation GetYUVOrientation();

private:
    
    bool FindIntersectCorners(vector<cv::Point>& corners, vector<ParametricLine> edges);
    void NormalizeMatrix(const Mat& src, Mat& dst, int intend, vector<cv::Point>& corner_points);
    bool IsParametricLineNone(ParametricLine line);
    bool ParametricIntersect(const ParametricLine& line1, const ParametricLine& line2, int *x, int *y);
    
private:
    
    Mat _frame;
    vector<ParametricLine> _edges;
    
    void *_bufferY = nullptr;
    size_t _bufferSizeY = 0;
    
    void *_bufferUV = nullptr;
    size_t _bufferSizeUV = 0;
    
    Lens24Orientation _grayOrientation;
    Lens24Orientation _yuvOrientation;
};

#endif /* FrameStorage_hpp */
