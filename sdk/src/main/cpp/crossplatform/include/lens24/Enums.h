#ifndef LENS24_ENUMS_H
#define LENS24_ENUMS_H

typedef enum Lens24Orientation {
    Lens24OrientationUnknown = 0,
    Lens24OrientationPortrait = 1,
    Lens24OrientationPortraitUpsideDown = 2,
    Lens24OrientationLandscapeRight = 3,
    Lens24OrientationLandscapeLeft = 4
} Lens24Orientation;

typedef enum Lens24Mode {
    Lens24ModeNone = 0,
    Lens24ModeNumber = 1,
    Lens24ModeDate = 2,
    Lens24ModeName = 4,
    Lens24ModeGrabCardImage = 8
} Lens24Mode;

/** @deprecated Use Lens24Orientation */
typedef Lens24Orientation Lens24RecognizerOrientation;
/** @deprecated Use Lens24Mode */
typedef Lens24Mode Lens24RecognizerMode;

#endif /* LENS24_ENUMS_H */
