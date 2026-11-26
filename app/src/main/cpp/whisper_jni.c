#include <jni.h>
#include <android/log.h>
#include <stdlib.h>
#include <string.h>
#include "whisper.h"

#define TAG "WhisperJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

JNIEXPORT jlong JNICALL
Java_com_drnitz_youcan_core_ai_WhisperLib_initContext(
        JNIEnv *env, jobject thiz, jstring model_path_str) {
    (void) thiz;
    if (model_path_str == NULL) {
        return 0;
    }
    const char *model_path_chars = (*env)->GetStringUTFChars(env, model_path_str, NULL);
    if (model_path_chars == NULL) {
        return 0;
    }
    struct whisper_context_params cparams = whisper_context_default_params();
    struct whisper_context *context = whisper_init_from_file_with_params(model_path_chars, cparams);
    (*env)->ReleaseStringUTFChars(env, model_path_str, model_path_chars);
    if (context == NULL) {
        LOGE("whisper_init_from_file_with_params failed");
    } else {
        LOGI("whisper context initialized");
    }
    return (jlong) (intptr_t) context;
}

JNIEXPORT void JNICALL
Java_com_drnitz_youcan_core_ai_WhisperLib_freeContext(
        JNIEnv *env, jobject thiz, jlong context_ptr) {
    (void) env;
    (void) thiz;
    if (context_ptr != 0) {
        struct whisper_context *context = (struct whisper_context *) (intptr_t) context_ptr;
        whisper_free(context);
    }
}

JNIEXPORT jstring JNICALL
Java_com_drnitz_youcan_core_ai_WhisperLib_fullTranscribe(
        JNIEnv *env, jobject thiz, jlong context_ptr, jint num_threads, jfloatArray audio_data) {
    (void) thiz;
    if (context_ptr == 0 || audio_data == NULL) {
        return NULL;
    }

    struct whisper_context *context = (struct whisper_context *) (intptr_t) context_ptr;
    const jsize audio_len = (*env)->GetArrayLength(env, audio_data);
    if (audio_len <= 0) {
        return (*env)->NewStringUTF(env, "");
    }

    jfloat *audio_arr = (*env)->GetFloatArrayElements(env, audio_data, NULL);
    if (audio_arr == NULL) {
        return NULL;
    }

    struct whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    params.print_realtime = false;
    params.print_progress = false;
    params.print_timestamps = false;
    params.print_special = false;
    params.translate = false;
    params.language = "en";
    params.n_threads = num_threads > 0 ? num_threads : 2;
    params.offset_ms = 0;
    params.no_context = true;
    params.single_segment = false;

    const int rc = whisper_full(context, params, audio_arr, audio_len);
    (*env)->ReleaseFloatArrayElements(env, audio_data, audio_arr, JNI_ABORT);

    if (rc != 0) {
        LOGE("whisper_full failed with code %d", rc);
        return NULL;
    }

    const int n_segments = whisper_full_n_segments(context);
    if (n_segments <= 0) {
        return (*env)->NewStringUTF(env, "");
    }

    size_t total_len = 1;
    for (int i = 0; i < n_segments; ++i) {
        const char *seg = whisper_full_get_segment_text(context, i);
        if (seg != NULL) {
            total_len += strlen(seg);
        }
    }

    char *out_buf = (char *) malloc(total_len);
    if (out_buf == NULL) {
        return NULL;
    }
    out_buf[0] = '\0';
    for (int i = 0; i < n_segments; ++i) {
        const char *seg = whisper_full_get_segment_text(context, i);
        if (seg != NULL) {
            strcat(out_buf, seg);
        }
    }

    jstring result = (*env)->NewStringUTF(env, out_buf);
    free(out_buf);
    return result;
}
