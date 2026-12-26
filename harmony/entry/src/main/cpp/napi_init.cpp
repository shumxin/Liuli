#include "libliuli_shared_api.h"
#include "napi/native_api.h"

static napi_env g_theme_env = nullptr;
static napi_ref g_theme_cb_ref = nullptr;

static void DispatchDarkThemeChanged(int isDark) {
    if (g_theme_env == nullptr || g_theme_cb_ref == nullptr) {
        return;
    }
    napi_handle_scope scope = nullptr;
    if (napi_open_handle_scope(g_theme_env, &scope) != napi_ok || scope == nullptr) {
        return;
    }
    napi_value cb = nullptr;
    if (napi_get_reference_value(g_theme_env, g_theme_cb_ref, &cb) == napi_ok && cb != nullptr) {
        napi_value undefined = nullptr;
        napi_value arg = nullptr;
        napi_value result = nullptr;
        napi_get_undefined(g_theme_env, &undefined);
        napi_get_boolean(g_theme_env, isDark != 0, &arg);
        napi_call_function(g_theme_env, undefined, cb, 1, &arg, &result);
    }
    napi_close_handle_scope(g_theme_env, scope);
}

static napi_value CreateMainArkUIViewController(napi_env env, napi_callback_info info) {
    return reinterpret_cast<napi_value>(MainArkUIViewController(env));
}

static napi_value UpdateSystemBarInsets(napi_env env, napi_callback_info info) {
    size_t argc = 4;
    napi_value args[4] = {nullptr, nullptr, nullptr, nullptr};
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) == napi_ok && argc >= 4) {
        int32_t left = 0;
        int32_t top = 0;
        int32_t right = 0;
        int32_t bottom = 0;
        napi_get_value_int32(env, args[0], &left);
        napi_get_value_int32(env, args[1], &top);
        napi_get_value_int32(env, args[2], &right);
        napi_get_value_int32(env, args[3], &bottom);
        LiuliUpdateSystemBarInsets(left, top, right, bottom);
    }
    napi_value undefined = nullptr;
    napi_get_undefined(env, &undefined);
    return undefined;
}

static napi_value SetDarkThemeObserver(napi_env env, napi_callback_info info) {
    if (g_theme_cb_ref != nullptr && g_theme_env != nullptr) {
        napi_delete_reference(g_theme_env, g_theme_cb_ref);
        g_theme_cb_ref = nullptr;
    }
    size_t argc = 1;
    napi_value arg = nullptr;
    if (napi_get_cb_info(env, info, &argc, &arg, nullptr, nullptr) == napi_ok && argc >= 1 && arg != nullptr) {
        napi_valuetype type = napi_undefined;
        if (napi_typeof(env, arg, &type) == napi_ok && type == napi_function) {
            g_theme_env = env;
            napi_create_reference(env, arg, 1, &g_theme_cb_ref);
            LiuliSetDarkThemeCallback(reinterpret_cast<void*>(DispatchDarkThemeChanged));
        } else {
            LiuliSetDarkThemeCallback(nullptr);
        }
    } else {
        LiuliSetDarkThemeCallback(nullptr);
    }
    napi_value undefined = nullptr;
    napi_get_undefined(env, &undefined);
    return undefined;
}

EXTERN_C_START
static napi_value Init(napi_env env, napi_value exports) {
    androidx_compose_ui_arkui_init(env, exports);
    napi_property_descriptor desc[] = {
        {"MainArkUIViewController", nullptr, CreateMainArkUIViewController, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"UpdateSystemBarInsets", nullptr, UpdateSystemBarInsets, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"SetDarkThemeObserver", nullptr, SetDarkThemeObserver, nullptr, nullptr, nullptr, napi_default, nullptr},
    };
    napi_define_properties(env, exports, sizeof(desc) / sizeof(desc[0]), desc);
    return exports;
}
EXTERN_C_END

static napi_module entryModule = {
    .nm_version = 1,
    .nm_flags = 0,
    .nm_filename = nullptr,
    .nm_register_func = Init,
    .nm_modname = "entry",
    .nm_priv = ((void*)0),
    .reserved = { 0 },
};

extern "C" __attribute__((constructor)) void RegisterEntryModule(void) {
    napi_module_register(&entryModule);
}
