#include <dlfcn.h>
#include <stdio.h>

typedef int (*py_bytes_main_fn)(int, char **);

int main(int argc, char **argv) {
    dlerror();
    void *handle = dlopen("libpython3.13.so", RTLD_NOW | RTLD_GLOBAL);
    if (handle == NULL) {
        const char *error = dlerror();
        fprintf(stderr, "python launcher: dlopen(libpython3.13.so) failed: %s\n",
                error != NULL ? error : "unknown error");
        return 127;
    }

    dlerror();
    py_bytes_main_fn py_bytes_main =
        (py_bytes_main_fn)dlsym(handle, "Py_BytesMain");
    const char *error = dlerror();
    if (error != NULL || py_bytes_main == NULL) {
        fprintf(stderr, "python launcher: dlsym(Py_BytesMain) failed: %s\n",
                error != NULL ? error : "symbol not found");
        return 127;
    }

    return py_bytes_main(argc, argv);
}
