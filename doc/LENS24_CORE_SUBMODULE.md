# Stage C1 submodule

After `lens24-core` is pushed to GitHub:

```bash
git submodule add https://github.com/vlasentiy/lens24-core.git sdk/src/main/cpp/lens24-core
```

Local iteration without `file://` (blocked by git config) uses `sync_core.sh` from a sibling checkout:

```bash
/path/to/lens24-core/scripts/sync_core.sh all /path/to/lens24a /path/to/lens24i
```

Then wire CMake `add_subdirectory(lens24-core)` per SHARED_CORE_PLAN Stage C1.
