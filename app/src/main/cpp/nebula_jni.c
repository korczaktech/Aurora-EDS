#include <jni.h>
#include <fcntl.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

extern int nebula_main(int argc, char **argv);
static pthread_mutex_t nebula_execution_lock = PTHREAD_MUTEX_INITIALIZER;

JNIEXPORT jint JNICALL
Java_br_com_korczaktech_auroraeds_compiler_NativeNebula_invokeNative(
    JNIEnv *env, jobject instance, jobjectArray java_args, jstring java_output_path
) {
    (void) instance;
    if (java_args == NULL || java_output_path == NULL) return 125;
    jsize count = (*env)->GetArrayLength(env, java_args);
    if (count < 1) return 125;

    char **argv = calloc((size_t) count + 1, sizeof(char *));
    if (argv == NULL) return 125;
    argv[0] = strdup("nebula");
    if (argv[0] == NULL) { free(argv); return 125; }

    for (jsize i = 0; i < count; ++i) {
        jstring item = (jstring) (*env)->GetObjectArrayElement(env, java_args, i);
        if (item == NULL) {
            for (jsize j = 0; j <= i; ++j) free(argv[j]);
            free(argv);
            return 125;
        }
        const char *utf = (*env)->GetStringUTFChars(env, item, NULL);
        if (utf == NULL) {
            (*env)->DeleteLocalRef(env, item);
            for (jsize j = 0; j <= i; ++j) free(argv[j]);
            free(argv);
            return 125;
        }
        argv[i + 1] = strdup(utf);
        (*env)->ReleaseStringUTFChars(env, item, utf);
        (*env)->DeleteLocalRef(env, item);
        if (argv[i + 1] == NULL) {
            for (jsize j = 0; j <= i + 1; ++j) free(argv[j]);
            free(argv);
            return 125;
        }
    }

    const char *output_path = (*env)->GetStringUTFChars(env, java_output_path, NULL);
    if (output_path == NULL) {
        for (jsize i = 0; i <= count; ++i) free(argv[i]);
        free(argv);
        return 125;
    }

    pthread_mutex_lock(&nebula_execution_lock);
    int output_fd = open(output_path, O_CREAT | O_TRUNC | O_WRONLY, 0600);
    (*env)->ReleaseStringUTFChars(env, java_output_path, output_path);
    if (output_fd < 0) {
        pthread_mutex_unlock(&nebula_execution_lock);
        for (jsize i = 0; i <= count; ++i) free(argv[i]);
        free(argv);
        return 125;
    }

    fflush(NULL);
    int saved_stdout = dup(STDOUT_FILENO);
    int saved_stderr = dup(STDERR_FILENO);
    int saved_cwd = open(".", O_RDONLY);
    if (saved_stdout < 0 || saved_stderr < 0 || saved_cwd < 0 ||
        dup2(output_fd, STDOUT_FILENO) < 0 || dup2(output_fd, STDERR_FILENO) < 0) {
        if (saved_stdout >= 0) close(saved_stdout);
        if (saved_stderr >= 0) close(saved_stderr);
        if (saved_cwd >= 0) close(saved_cwd);
        close(output_fd);
        pthread_mutex_unlock(&nebula_execution_lock);
        for (jsize i = 0; i <= count; ++i) free(argv[i]);
        free(argv);
        return 125;
    }
    close(output_fd);

    char *entry_copy = NULL;
    if (count >= 2 && argv[2][0] == '/') {
        entry_copy = strdup(argv[2]);
        if (entry_copy != NULL) {
            char *slash = strrchr(entry_copy, '/');
            if (slash != NULL) {
                char *filename = strdup(slash + 1);
                if (filename != NULL) {
                    if (slash == entry_copy) slash[1] = 0;
                    else *slash = 0;
                    if (chdir(entry_copy) == 0) {
                        free(argv[2]);
                        argv[2] = filename;
                        filename = NULL;
                    }
                    free(filename);
                }
            }
        }
    }

    int result = nebula_main((int) count + 1, argv);
    fflush(NULL);
    dup2(saved_stdout, STDOUT_FILENO);
    dup2(saved_stderr, STDERR_FILENO);
    fchdir(saved_cwd);
    close(saved_stdout);
    close(saved_stderr);
    close(saved_cwd);
    free(entry_copy);

    pthread_mutex_unlock(&nebula_execution_lock);
    for (jsize i = 0; i <= count; ++i) free(argv[i]);
    free(argv);
    return result;
}
