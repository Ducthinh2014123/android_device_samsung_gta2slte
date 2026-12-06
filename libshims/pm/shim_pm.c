#define _GNU_SOURCE
#include <dlfcn.h>
#include <stdint.h>

typedef void (*inc_strong_fn_t)(const void *, const void *);

__attribute__((noinline, optnone))
static void call_inc_strong_off_page(inc_strong_fn_t fn, const void *self, const void *id) {
    // Bump stack by 8KB so RefBase::incStrong()'s frame is in a different 4KB page
    // than stack-allocated RefBase objects in Pie 32-bit pm-service.
    volatile unsigned char *pad = (volatile unsigned char *)__builtin_alloca(8192);
    for (int i = 0; i < 8192; i += 64) {
        pad[i] = 1;
    }
    fn(self, id);
    pad[0] = 0;
}

void _ZNK7android7RefBase9incStrongEPKv(const void *self, const void *id) {
    static inc_strong_fn_t real_fn = 0;
    if (!real_fn) {
        real_fn = (inc_strong_fn_t)dlsym(RTLD_NEXT, "_ZNK7android7RefBase9incStrongEPKv");
    }
    if (!real_fn) return;
    call_inc_strong_off_page(real_fn, self, id);
}
