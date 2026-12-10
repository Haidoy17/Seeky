/*
 * Seeky · captura do som do Edge (5.64).
 *
 *   seeky-captura.exe <pid> <saida.wav>
 *
 * Records what the process tree of <pid> plays (Windows 10 build 20348+ / Windows 11: only that
 * program, nothing else of the computer) or, where Windows cannot do that, the whole sound of the
 * computer (loopback of the default output). Writes 16-bit stereo PCM WAV. Pauses in the speech are kept
 * (silence is written for the time nothing plays), but nothing before the first sound. It stops when a line
 * "stop" (or the end) arrives on its standard input, or after 4 hours.
 *
 * Standard output: "MODE process" or "MODE system", then "READY", and at the end "DONE <frames>".
 *   seeky-captura.exe --awake   (5.78: keeps the screen on while a video plays, until "stop" or the end of stdin)
 *
 * Exit codes: 0 ok, 2 bad arguments, 3 the file could not be written, 4 no way to capture.
 */
#define COBJMACROS
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <initguid.h>
#include <mmdeviceapi.h>
#include <audioclient.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

typedef enum { ACT_DEFAULT = 0, ACT_PROCESS_LOOPBACK = 1 } ACT_TYPE;
typedef enum { LOOP_INCLUDE_TREE = 0, LOOP_EXCLUDE_TREE = 1 } LOOP_MODE;
typedef struct { DWORD TargetProcessId; LOOP_MODE ProcessLoopbackMode; } LOOP_PARAMS;
typedef struct { ACT_TYPE ActivationType; LOOP_PARAMS ProcessLoopbackParams; } ACT_PARAMS;
typedef HRESULT (WINAPI *ActivateFn)(LPCWSTR, REFIID, PROPVARIANT *, IActivateAudioInterfaceCompletionHandler *, IActivateAudioInterfaceAsyncOperation **);

DEFINE_GUID(SEEKY_IID_IAgileObject, 0x94ea2b94, 0xe9cc, 0x49e0, 0xc0, 0xff, 0xee, 0x64, 0xca, 0x8f, 0x5b, 0x90);
DEFINE_GUID(SEEKY_IID_IAudioClient, 0x1cb9ad4c, 0xdbfa, 0x4c32, 0xb1, 0x78, 0xc2, 0xf5, 0x68, 0xa7, 0x03, 0xb2);
DEFINE_GUID(SEEKY_IID_IAudioCaptureClient, 0xc8adbd64, 0xe71e, 0x48a0, 0xa4, 0xde, 0x18, 0x5c, 0x39, 0x5c, 0xd3, 0x17);
DEFINE_GUID(SEEKY_IID_Handler, 0x41d949ab, 0x9862, 0x444a, 0x80, 0xf6, 0xc2, 0x61, 0x33, 0x4d, 0xa5, 0xeb);
DEFINE_GUID(SEEKY_CLSID_MMDeviceEnumerator, 0xbcde0395, 0xe52f, 0x467c, 0x8e, 0x3d, 0xc4, 0x57, 0x92, 0x91, 0x69, 0x2e);
DEFINE_GUID(SEEKY_IID_IMMDeviceEnumerator, 0xa95664d2, 0x9614, 0x4f35, 0xa7, 0x46, 0xde, 0x8d, 0xb6, 0x36, 0x17, 0xe6);
DEFINE_GUID(SEEKY_FLOAT, 0x00000003, 0x0000, 0x0010, 0x80, 0x00, 0x00, 0xaa, 0x00, 0x38, 0x9b, 0x71);

/* ---- the completion handler of ActivateAudioInterfaceAsync (a tiny agile COM object) ---- */
typedef struct { IActivateAudioInterfaceCompletionHandler iface; LONG refs; HANDLE done; } Handler;
static HRESULT STDMETHODCALLTYPE h_query(IActivateAudioInterfaceCompletionHandler *self, REFIID riid, void **out) {
    if (IsEqualIID(riid, &IID_IUnknown) || IsEqualIID(riid, &SEEKY_IID_Handler) || IsEqualIID(riid, &SEEKY_IID_IAgileObject)) { *out = self; InterlockedIncrement(&((Handler *) self)->refs); return S_OK; }
    *out = NULL; return E_NOINTERFACE;
}
static ULONG STDMETHODCALLTYPE h_addref(IActivateAudioInterfaceCompletionHandler *self) { return InterlockedIncrement(&((Handler *) self)->refs); }
static ULONG STDMETHODCALLTYPE h_release(IActivateAudioInterfaceCompletionHandler *self) { return InterlockedDecrement(&((Handler *) self)->refs); }
static HRESULT STDMETHODCALLTYPE h_completed(IActivateAudioInterfaceCompletionHandler *self, IActivateAudioInterfaceAsyncOperation *op) { (void) op; SetEvent(((Handler *) self)->done); return S_OK; }
static IActivateAudioInterfaceCompletionHandlerVtbl handler_vtbl = { h_query, h_addref, h_release, h_completed };

static IAudioClient *process_client(DWORD pid) {
    HMODULE lib = LoadLibraryW(L"Mmdevapi.dll"); if (!lib) return NULL;
    ActivateFn activate = (ActivateFn) GetProcAddress(lib, "ActivateAudioInterfaceAsync"); if (!activate) return NULL;
    ACT_PARAMS params; ZeroMemory(&params, sizeof params);
    params.ActivationType = ACT_PROCESS_LOOPBACK; params.ProcessLoopbackParams.TargetProcessId = pid; params.ProcessLoopbackParams.ProcessLoopbackMode = LOOP_INCLUDE_TREE;
    PROPVARIANT pv; PropVariantInit(&pv); pv.vt = VT_BLOB; pv.blob.cbSize = sizeof params; pv.blob.pBlobData = (BYTE *) &params;
    Handler h = { { &handler_vtbl }, 1, CreateEventW(NULL, TRUE, FALSE, NULL) };
    IActivateAudioInterfaceAsyncOperation *op = NULL;
    HRESULT hr = activate(L"VAD\\Process_Loopback", &SEEKY_IID_IAudioClient, &pv, &h.iface, &op);
    if (FAILED(hr) || !op) { CloseHandle(h.done); return NULL; }
    if (WaitForSingleObject(h.done, 10000) != WAIT_OBJECT_0) { CloseHandle(h.done); return NULL; }
    HRESULT result = E_FAIL; IUnknown *unknown = NULL;
    hr = IActivateAudioInterfaceAsyncOperation_GetActivateResult(op, &result, &unknown);
    IActivateAudioInterfaceAsyncOperation_Release(op); CloseHandle(h.done);
    if (FAILED(hr) || FAILED(result) || !unknown) return NULL;
    IAudioClient *client = NULL; hr = IUnknown_QueryInterface(unknown, &SEEKY_IID_IAudioClient, (void **) &client); IUnknown_Release(unknown);
    return SUCCEEDED(hr) ? client : NULL;
}
static IAudioClient *system_client(void) {
    IMMDeviceEnumerator *e = NULL; IMMDevice *dev = NULL; IAudioClient *client = NULL;
    if (FAILED(CoCreateInstance(&SEEKY_CLSID_MMDeviceEnumerator, NULL, CLSCTX_ALL, &SEEKY_IID_IMMDeviceEnumerator, (void **) &e))) return NULL;
    if (SUCCEEDED(IMMDeviceEnumerator_GetDefaultAudioEndpoint(e, eRender, eConsole, &dev))) { IMMDevice_Activate(dev, &SEEKY_IID_IAudioClient, CLSCTX_ALL, NULL, (void **) &client); IMMDevice_Release(dev); }
    IMMDeviceEnumerator_Release(e); return client;
}

/* ---- output ---- */
static FILE *out; static unsigned long long frames; static int rate = 48000;
static void header(unsigned long long n) {
    unsigned int data = (unsigned int) (n * 4 > 0xFFFFFFF0ULL ? 0xFFFFFFF0ULL : n * 4), riff = data + 36, byte_rate = rate * 4, fmt = 16; unsigned short pcm = 1, ch = 2, align = 4, bits = 16;
    fseek(out, 0, SEEK_SET); fwrite("RIFF", 1, 4, out); fwrite(&riff, 4, 1, out); fwrite("WAVEfmt ", 1, 8, out); fwrite(&fmt, 4, 1, out);
    fwrite(&pcm, 2, 1, out); fwrite(&ch, 2, 1, out); fwrite(&rate, 4, 1, out); fwrite(&byte_rate, 4, 1, out); fwrite(&align, 2, 1, out); fwrite(&bits, 2, 1, out);
    fwrite("data", 1, 4, out); fwrite(&data, 4, 1, out); fseek(out, 0, SEEK_END);
}
static void silence(unsigned long long n) { static short zero[2 * 4800]; while (n > 0) { unsigned long long k = n > 4800 ? 4800 : n; fwrite(zero, 4, (size_t) k, out); frames += k; n -= k; } }
static short clip(float v) { if (v > 1.f) v = 1.f; if (v < -1.f) v = -1.f; return (short) (v * 32767.f); }

static volatile LONG stopping = 0;
static DWORD WINAPI watch_input(LPVOID unused) {
    (void) unused; char line[64];
    while (fgets(line, sizeof line, stdin)) if (strncmp(line, "stop", 4) == 0) break;
    InterlockedExchange(&stopping, 1); return 0;
}

int wmain(int argc, wchar_t **argv) {
    if (argc == 2 && wcscmp(argv[1], L"--awake") == 0) {
        /* 5.78: keeps the screen on and the computer awake while a video plays in the Seeky. Ends when a line "stop"
         * or the end of the standard input arrives (the Seeky closed or paused), and Windows forgets the request. */
        if (!SetThreadExecutionState(ES_CONTINUOUS | ES_SYSTEM_REQUIRED | ES_DISPLAY_REQUIRED)) { printf("FAILED\n"); fflush(stdout); return 4; }
        printf("AWAKE\n"); fflush(stdout);
        char line[64]; while (fgets(line, sizeof line, stdin)) { if (strncmp(line, "stop", 4) == 0) break; }
        SetThreadExecutionState(ES_CONTINUOUS); return 0;
    }
    if (argc == 2 && wcscmp(argv[1], L"--info") == 0) {
        /* what this computer offers: a sound output, and the Windows build (process capture needs 20348+) */
        CoInitializeEx(NULL, COINIT_MULTITHREADED);
        IAudioClient *c = system_client(); OSVERSIONINFOW v; ZeroMemory(&v, sizeof v); v.dwOSVersionInfoSize = sizeof v;
        typedef LONG (WINAPI *RtlFn)(OSVERSIONINFOW *); RtlFn rtl = (RtlFn) GetProcAddress(GetModuleHandleW(L"ntdll.dll"), "RtlGetVersion"); if (rtl) rtl(&v);
        printf("OUTPUT %s\nBUILD %lu\n", c ? "yes" : "none", (unsigned long) v.dwBuildNumber); if (c) IAudioClient_Release(c); fflush(stdout); return 0;
    }
    if (argc < 3) { fprintf(stderr, "uso: seeky-captura <pid> <saida.wav>\n"); return 2; }
    DWORD pid = (DWORD) _wtoi(argv[1]);
    out = _wfopen(argv[2], L"wb"); if (!out) return 3;
    header(0);
    CoInitializeEx(NULL, COINIT_MULTITHREADED);

    int process = 0; IAudioClient *client = pid ? process_client(pid) : NULL;
    WAVEFORMATEX want; ZeroMemory(&want, sizeof want);
    want.wFormatTag = WAVE_FORMAT_PCM; want.nChannels = 2; want.nSamplesPerSec = 48000; want.wBitsPerSample = 16; want.nBlockAlign = 4; want.nAvgBytesPerSec = 48000 * 4;
    WAVEFORMATEX *fmt = NULL; int is_float = 0, channels = 2, bits = 16;
    HANDLE ready = CreateEventW(NULL, FALSE, FALSE, NULL);
    if (client) {
        HRESULT hr = IAudioClient_Initialize(client, AUDCLNT_SHAREMODE_SHARED, AUDCLNT_STREAMFLAGS_LOOPBACK | AUDCLNT_STREAMFLAGS_EVENTCALLBACK | AUDCLNT_STREAMFLAGS_AUTOCONVERTPCM, 2000000, 0, &want, NULL);
        if (SUCCEEDED(hr) && SUCCEEDED(IAudioClient_SetEventHandle(client, ready))) process = 1; else { IAudioClient_Release(client); client = NULL; }
    }
    if (!client) {
        client = system_client(); if (!client) { fclose(out); printf("MODE none\n"); fflush(stdout); return 4; }
        if (FAILED(IAudioClient_GetMixFormat(client, &fmt))) { fclose(out); return 4; }
        if (FAILED(IAudioClient_Initialize(client, AUDCLNT_SHAREMODE_SHARED, AUDCLNT_STREAMFLAGS_LOOPBACK, 2000000, 0, fmt, NULL))) { fclose(out); printf("MODE none\n"); fflush(stdout); return 4; }
        rate = (int) fmt->nSamplesPerSec; channels = fmt->nChannels; bits = fmt->wBitsPerSample;
        is_float = fmt->wFormatTag == WAVE_FORMAT_IEEE_FLOAT || (fmt->wFormatTag == WAVE_FORMAT_EXTENSIBLE && IsEqualGUID(&((WAVEFORMATEXTENSIBLE *) fmt)->SubFormat, &SEEKY_FLOAT));
        if (!is_float && bits != 16) { fclose(out); printf("MODE none\n"); fflush(stdout); return 4; }
    }
    IAudioCaptureClient *capture = NULL;
    if (FAILED(IAudioClient_GetService(client, &SEEKY_IID_IAudioCaptureClient, (void **) &capture))) { fclose(out); return 4; }
    if (FAILED(IAudioClient_Start(client))) { fclose(out); return 4; }
    printf("MODE %s\nREADY\n", process ? "process" : "system"); fflush(stdout);
    CreateThread(NULL, 0, watch_input, NULL, 0, NULL);

    LARGE_INTEGER freq, first, now; QueryPerformanceFrequency(&freq); int started = 0; DWORD began = GetTickCount();
    short *conv = NULL; size_t conv_size = 0;
    while (!stopping && GetTickCount() - began < 4u * 3600u * 1000u) {
        if (process) WaitForSingleObject(ready, 50); else Sleep(10);
        UINT32 packet = 0;
        while (SUCCEEDED(IAudioCaptureClient_GetNextPacketSize(capture, &packet)) && packet > 0) {
            BYTE *data = NULL; UINT32 n = 0; DWORD flags = 0;
            if (FAILED(IAudioCaptureClient_GetBuffer(capture, &data, &n, &flags, NULL, NULL))) break;
            int quiet = (flags & AUDCLNT_BUFFERFLAGS_SILENT) != 0;
            if (!started && !quiet) {
                /* the system capture sends silence all the time: start at the first real sound */
                int loud = 0;
                if (is_float) { float *f = (float *) data; for (UINT32 i = 0; i < n * channels && !loud; i++) loud = f[i] > 0.0005f || f[i] < -0.0005f; }
                else { short *s = (short *) data; for (UINT32 i = 0; i < n * channels && !loud; i++) loud = s[i] > 16 || s[i] < -16; }
                if (loud) { started = 1; QueryPerformanceCounter(&first); }
            }
            if (started) {
                /* keep pauses: when Edge plays nothing for a while, write the same time of silence */
                QueryPerformanceCounter(&now);
                unsigned long long should = (unsigned long long) ((now.QuadPart - first.QuadPart) * (double) rate / freq.QuadPart);
                if (should > frames + n + rate / 5) silence(should - frames - n);
                if (quiet) silence(n);
                else if (!is_float && channels == 2) { fwrite(data, 4, n, out); frames += n; }
                else {
                    if (conv_size < n * 2) { conv_size = n * 2; conv = (short *) realloc(conv, conv_size * sizeof(short)); }
                    for (UINT32 i = 0; i < n; i++) for (int c = 0; c < 2; c++) {
                        int from = c < channels ? c : 0;
                        conv[i * 2 + c] = is_float ? clip(((float *) data)[i * channels + from]) : ((short *) data)[i * channels + from];
                    }
                    fwrite(conv, 4, n, out); frames += n;
                }
            }
            IAudioCaptureClient_ReleaseBuffer(capture, n);
        }
    }
    IAudioClient_Stop(client);
    header(frames); fclose(out);
    printf("DONE %llu\n", frames); fflush(stdout);
    return 0;
}
