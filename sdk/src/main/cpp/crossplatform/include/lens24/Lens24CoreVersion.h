#ifndef LENS24_CORE_VERSION_H
#define LENS24_CORE_VERSION_H

#ifdef __cplusplus
extern "C" {
#endif

/** Tag, or `<tag>+local.<sha>[.dirty]` for non-tag builds. */
const char* Lens24CoreVersion(void);

#ifdef __cplusplus
}
#endif

#endif /* LENS24_CORE_VERSION_H */
