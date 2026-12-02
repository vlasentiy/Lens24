
#include "CaffeNeuralNetwork.h"
#include "CaffeDatumList.h"
#include "Utils.h"

CCaffeNeuralNetwork::CCaffeNeuralNetwork(const shared_ptr<IServiceContainer>& serviceContainer, const string& name,
                                         const string& pathToNetStructure, const string& pathToNetModel,
                                         const string& pathToMeanFile) :
                                        _serviceContainer(serviceContainer), _name(name), _isDeployed(false)
{
    if(auto serviceContainer = _serviceContainer.lock()) {
        _objectFactory = serviceContainer->resolve<INeuralNetworkObjectFactory>();
        
        caffe::NetParameter netparam;
        
        if (ReadProtoFromTextFile(pathToNetStructure, &netparam)) {
            // instantiate network with structure
            _caffeNet = shared_ptr<caffe::Net<float>>(new caffe::Net<float>(netparam));
            
            // get trained data from binary file
            caffe::NetParameter netparamData;
            
            if (ReadProtoFromBinaryFile(pathToNetModel, &netparamData)) {
                _caffeNet->CopyTrainedLayersFrom(netparamData);
                _isDeployed = true;
            }
        }
    }
}

CCaffeNeuralNetwork::~CCaffeNeuralNetwork() {}

bool CCaffeNeuralNetwork::IsDeployed() const
{
    return _isDeployed;
}

const string CCaffeNeuralNetwork::GetName()
{
    return _name;
}

bool CCaffeNeuralNetwork::Predict(const shared_ptr<INeuralNetworkDatumList>& datumList, shared_ptr<INeuralNetworkResultList>& resultList)
{
    if (!_isDeployed || !_caffeNet || !resultList) {
        return false;
    }
    
    shared_ptr<CCaffeDatumList> datumImplPtr = dynamic_pointer_cast<CCaffeDatumList>(datumList);
    if (!datumImplPtr) {
        return false;
    }
    
    vector<cv::Mat> blobs = datumImplPtr->GetBlobs();
    if (blobs.empty() || _caffeNet->input_blobs().empty()) {
        return false;
    }
    
    caffe::Blob<float> *inputBlob = _caffeNet->input_blobs()[0];

    float *blobData = inputBlob->mutable_cpu_data();
    
    const int size = inputBlob->width()*inputBlob->height();
    const int capacity = inputBlob->num();
    
    if (size <= 0 || capacity <= 0) {
        return false;
    }
    
    // The net has a fixed batch. Zero the whole input first so a short batch cannot
    // decode leftovers from the previous frame as real samples.
    memset(blobData, 0, sizeof(float) * inputBlob->count());
    
    int filled = 0;
    for (auto it = begin(blobs); it < end(blobs) && filled < capacity; ++it) {
        cv::Mat blob = *it;
        
        if (blob.empty() || blob.data == nullptr || !blob.isContinuous() ||
            blob.type() != CV_32FC1 || blob.total() != (size_t)size) {
            continue;
        }
        
        memcpy(blobData, blob.data, sizeof(float)*size);
        blobData += size;
        filled++;
    }
    
    if (filled == 0) {
        return false;
    }
    
    _caffeNet->ForwardPrefilled();

    if (_caffeNet->output_blobs().empty()) {
        return false;
    }
    
    const caffe::Blob<float> *outputData = _caffeNet->output_blobs()[0];
    
    // Only report as many results as we actually supplied inputs for.
    ProcessResult(outputData, resultList, filled);
    return true;
}

void CCaffeNeuralNetwork::ProcessResult(const caffe::Blob<float>* output, shared_ptr<INeuralNetworkResultList>& resultList, int sampleCount)
{
    int batchSize = output->num();
    if (batchSize <= 0) {
        return;
    }
    
    int singleSampleNeuronsCount = output->count()/batchSize;
    int count = 0;
    
    if (sampleCount > 0 && sampleCount < batchSize) {
        batchSize = sampleCount;
    }
    
    for (int n=0; n<batchSize; n++) {
        vector<pair<int, float>> rawResultPtr;
        
        float maxValue= 0;
        int   maxIndex= 0;
        for (int i=0; i<singleSampleNeuronsCount; i++) {
            float val= output->cpu_data()[count];
            if (val > maxValue)
            {
                maxValue = val;
                maxIndex = i;
            }
            
            rawResultPtr.push_back(pair<int, float>(i, val));
            
            count++;
        }
        
        if(auto objectFactory = _objectFactory.lock()) {
            shared_ptr<INeuralNetworkResult> result = objectFactory->CreateNeuralNetworkResult(rawResultPtr, maxIndex, maxValue);
            resultList->PushBack(result);
        }
    }
}

