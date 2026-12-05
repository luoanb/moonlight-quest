// Sunshine 输入报文验证工具：建立一次最小 Moonlight 会话，按固定顺序发送 9 类输入。
// 仅用于本机验证，不进入 APK，不修改产品代码与串流协议。

#include "Limelight.h"

#include <errno.h>
#include <stdarg.h>
#include <stdbool.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <unistd.h>

#define PROBE_APP_VERSION "7.1.431.-1"
#define RIKEY_HEX_LEN 32
#define DEFAULT_STEP_DELAY_MS 400

typedef struct {
    const char *serverAddress;aa
    const char *rtspSessionUrl;
    unsigned char riKey[16];
    uint32_t riKeyId;
    int width;
    int height;
    int fps;
    int stepDelayMs;
    bool dryRun;
} ProbeRequest;

typedef enum {
    OUTCOME_PASS = 0,
    OUTCOME_FAIL,
    OUTCOME_UNSUPPORTED,
} Outcome;

static volatile bool g_connectionStarted = false;
static volatile bool g_connectionFailed = false;
static volatile int g_connectionError = 0;

static void sleepMs(int ms) {
    struct timespec ts;
    ts.tv_sec = ms / 1000;
    ts.tv_nsec = (long)(ms % 1000) * 1000000L;
    nanosleep(&ts, NULL);
}

static void utcStamp(char *buf, size_t len) {
    time_t now = time(NULL);
    struct tm tmNow;
    gmtime_r(&now, &tmNow);
    strftime(buf, len, "%Y-%m-%dT%H:%M:%SZ", &tmNow);
}

static void clStageStarting(int stage) {
    printf("stage start: %s\n", LiGetStageName(stage));
    fflush(stdout);
}

static void clStageComplete(int stage) {
    printf("stage done: %s\n", LiGetStageName(stage));
    fflush(stdout);
}

static void clStageFailed(int stage, int errorCode) {
    g_connectionFailed = true;
    g_connectionError = errorCode;
    printf("stage failed: %s error=%d\n", LiGetStageName(stage), errorCode);
    fflush(stdout);
}

static void clConnectionStarted(void) {
    g_connectionStarted = true;
    printf("connection started\n");
    fflush(stdout);
}

static void clConnectionTerminated(int errorCode) {
    printf("connection terminated error=%d\n", errorCode);
    fflush(stdout);
}

static void clLogMessage(const char *format, ...) {
    va_list args;
    va_start(args, format);
    vprintf(format, args);
    va_end(args);
    fflush(stdout);
}

static void printStepHeader(int index, const char *interaction, const char *api,
                            const char *magic, const char *params) {
    char stamp[32];
    utcStamp(stamp, sizeof(stamp));
    printf("[%d/9] interaction=%s api=%s magic=%s params=%s at=%s\n",
           index, interaction, api, magic, params, stamp);
    fflush(stdout);
}

static void printStepResult(int index, Outcome outcome, const char *reason) {
    const char *text = (outcome == OUTCOME_PASS) ? "通过" :
                       (outcome == OUTCOME_UNSUPPORTED) ? "未验证" : "失败";
    if (reason != NULL && reason[0] != '\0') {
        printf("[%d/9] result=%s reason=%s\n", index, text, reason);
    } else {
        printf("[%d/9] result=%s\n", index, text);
    }
    fflush(stdout);
}

static void printStepSkipped(int index) {
    printf("[%d/9] result=未执行\n", index);
    fflush(stdout);
}

static Outcome classify(int firstResult, int secondResult) {
    if (firstResult >= 0 && secondResult >= 0) {
        return OUTCOME_PASS;
    }
    if (firstResult == LI_ERR_UNSUPPORTED || secondResult == LI_ERR_UNSUPPORTED) {
        return OUTCOME_UNSUPPORTED;
    }
    return OUTCOME_FAIL;
}

static int sendRelativeMouse(int delayMs) {
    int rc1 = LiSendMouseMoveEvent(150, 0);
    sleepMs(delayMs);
    int rc2 = LiSendMouseMoveEvent(-150, 0);
    sleepMs(delayMs);
    return (rc1 < 0) ? rc1 : rc2;
}

static int sendAbsoluteMouse(int width, int height, int delayMs) {
    int rc = LiSendMousePositionEvent(100, 100, (short)width, (short)height);
    sleepMs(delayMs);
    if (rc < 0) {
        return rc;
    }
    rc = LiSendMousePositionEvent((short)(width - 100), (short)(height - 100),
                                  (short)width, (short)height);
    sleepMs(delayMs);
    return rc;
}

static int sendButtonBatch(int delayMs) {
    const int buttons[] = {BUTTON_LEFT, BUTTON_MIDDLE, BUTTON_RIGHT};
    for (size_t i = 0; i < sizeof(buttons) / sizeof(buttons[0]); i++) {
        int rc = LiSendMouseButtonEvent(BUTTON_ACTION_PRESS, buttons[i]);
        sleepMs(delayMs / 2);
        if (rc < 0) {
            return rc;
        }
        rc = LiSendMouseButtonEvent(BUTTON_ACTION_RELEASE, buttons[i]);
        sleepMs(delayMs / 2);
        if (rc < 0) {
            return rc;
        }
    }
    return 0;
}

static int sendSideButtons(int delayMs) {
    const int buttons[] = {BUTTON_X1, BUTTON_X2};
    for (size_t i = 0; i < sizeof(buttons) / sizeof(buttons[0]); i++) {
        int rc = LiSendMouseButtonEvent(BUTTON_ACTION_PRESS, buttons[i]);
        sleepMs(delayMs / 2);
        if (rc < 0) {
            return rc;
        }
        rc = LiSendMouseButtonEvent(BUTTON_ACTION_RELEASE, buttons[i]);
        sleepMs(delayMs / 2);
        if (rc < 0) {
            return rc;
        }
    }
    return 0;
}

static int sendVerticalScroll(int delayMs) {
    int rc = LiSendScrollEvent(1);
    sleepMs(delayMs);
    if (rc < 0) {
        return rc;
    }
    rc = LiSendScrollEvent(-1);
    sleepMs(delayMs);
    if (rc < 0) {
        return rc;
    }
    rc = LiSendHighResScrollEvent(120);
    sleepMs(delayMs);
    if (rc < 0) {
        return rc;
    }
    return LiSendHighResScrollEvent(-120);
}

static int sendHorizontalScroll(int delayMs) {
    int rc = LiSendHighResHScrollEvent(120);
    sleepMs(delayMs);
    if (rc < 0) {
        return rc;
    }
    return LiSendHighResHScrollEvent(-120);
}

static int sendKeyboard(int delayMs) {
    int rc = LiSendKeyboardEvent(0x41, KEY_ACTION_DOWN, 0);
    sleepMs(delayMs / 2);
    if (rc < 0) {
        return rc;
    }
    rc = LiSendKeyboardEvent(0x41, KEY_ACTION_UP, 0);
    sleepMs(delayMs / 2);
    if (rc < 0) {
        return rc;
    }
    rc = LiSendKeyboardEvent(0x41, KEY_ACTION_DOWN, MODIFIER_SHIFT);
    sleepMs(delayMs / 2);
    if (rc < 0) {
        return rc;
    }
    return LiSendKeyboardEvent(0x41, KEY_ACTION_UP, MODIFIER_SHIFT);
}

static int sendTouch(int delayMs) {
    const uint32_t pointerId = 1;
    int rc = LiSendTouchEvent(LI_TOUCH_EVENT_HOVER, pointerId, 0.5f, 0.5f,
                              0.5f, 0.0f, 0.0f, LI_ROT_UNKNOWN);
    sleepMs(delayMs);
    if (rc < 0) {
        return rc;
    }
    rc = LiSendTouchEvent(LI_TOUCH_EVENT_DOWN, pointerId, 0.5f, 0.5f,
                          0.5f, 0.0f, 0.0f, LI_ROT_UNKNOWN);
    sleepMs(delayMs);
    if (rc < 0) {
        return rc;
    }
    rc = LiSendTouchEvent(LI_TOUCH_EVENT_MOVE, pointerId, 0.6f, 0.6f,
                          0.5f, 0.0f, 0.0f, LI_ROT_UNKNOWN);
    sleepMs(delayMs);
    if (rc < 0) {
        return rc;
    }
    return LiSendTouchEvent(LI_TOUCH_EVENT_UP, pointerId, 0.6f, 0.6f,
                            0.5f, 0.0f, 0.0f, LI_ROT_UNKNOWN);
}

static int sendPen(int delayMs) {
    int rc = LiSendPenEvent(LI_TOUCH_EVENT_HOVER, LI_TOOL_TYPE_PEN, 0,
                            0.5f, 0.5f, 0.5f, 0.0f, 0.0f,
                            LI_ROT_UNKNOWN, LI_TILT_UNKNOWN);
    sleepMs(delayMs);
    if (rc < 0) {
        return rc;
    }
    rc = LiSendPenEvent(LI_TOUCH_EVENT_DOWN, LI_TOOL_TYPE_PEN, LI_PEN_BUTTON_PRIMARY,
                        0.5f, 0.5f, 0.5f, 0.0f, 0.0f,
                        LI_ROT_UNKNOWN, LI_TILT_UNKNOWN);
    sleepMs(delayMs);
    if (rc < 0) {
        return rc;
    }
    rc = LiSendPenEvent(LI_TOUCH_EVENT_MOVE, LI_TOOL_TYPE_PEN, LI_PEN_BUTTON_PRIMARY,
                        0.6f, 0.6f, 0.5f, 0.0f, 0.0f,
                        LI_ROT_UNKNOWN, LI_TILT_UNKNOWN);
    sleepMs(delayMs);
    if (rc < 0) {
        return rc;
    }
    return LiSendPenEvent(LI_TOUCH_EVENT_UP, LI_TOOL_TYPE_PEN, 0,
                          0.6f, 0.6f, 0.5f, 0.0f, 0.0f,
                          LI_ROT_UNKNOWN, LI_TILT_UNKNOWN);
}

static void usage(const char *prog) {
    fprintf(stderr,
            "用法: %s --server <addr> --rtsp <sessionUrl0> --rikey <32位十六进制> --rikeyid <id>\n"
            "          [--width 1920] [--height 1080] [--fps 60] [--step-delay-ms 400] [--dry-run]\n",
            prog);
}

static bool parseHexKey(const char *text, unsigned char out[16]) {
    if (strlen(text) != RIKEY_HEX_LEN) {
        return false;
    }
    for (size_t i = 0; i < 16; i++) {
        unsigned int value = 0;
        if (sscanf(text + i * 2, "%2x", &value) != 1) {
            return false;
        }
        out[i] = (unsigned char)value;
    }
    return true;
}

static bool parseArgs(int argc, char **argv, ProbeRequest *req) {
    memset(req, 0, sizeof(*req));
    req->width = 1920;
    req->height = 1080;
    req->fps = 60;
    req->stepDelayMs = DEFAULT_STEP_DELAY_MS;
    bool hasRiKey = false;
    bool hasRiKeyId = false;

    for (int i = 1; i < argc; i++) {
        const char *arg = argv[i];
        if (strcmp(arg, "--dry-run") == 0) {
            req->dryRun = true;
            continue;
        }
        if (strcmp(arg, "--help") == 0 || strcmp(arg, "-h") == 0) {
            usage(argv[0]);
            exit(0);
        }
        if (i + 1 >= argc) {
            fprintf(stderr, "缺少参数值: %s\n", arg);
            return false;
        }
        const char *value = argv[++i];
        if (strcmp(arg, "--server") == 0) {
            req->serverAddress = value;
        } else if (strcmp(arg, "--rtsp") == 0) {
            req->rtspSessionUrl = value;
        } else if (strcmp(arg, "--rikey") == 0) {
            if (!parseHexKey(value, req->riKey)) {
                fprintf(stderr, "rikey 必须是 32 位十六进制\n");
                return false;
            }
            hasRiKey = true;
        } else if (strcmp(arg, "--rikeyid") == 0) {
            char *end = NULL;
            errno = 0;
            unsigned long parsed = strtoul(value, &end, 0);
            if (errno != 0 || end == value || *end != '\0') {
                fprintf(stderr, "rikeyid 非法: %s\n", value);
                return false;
            }
            req->riKeyId = (uint32_t)parsed;
            hasRiKeyId = true;
        } else if (strcmp(arg, "--width") == 0) {
            req->width = atoi(value);
        } else if (strcmp(arg, "--height") == 0) {
            req->height = atoi(value);
        } else if (strcmp(arg, "--fps") == 0) {
            req->fps = atoi(value);
        } else if (strcmp(arg, "--step-delay-ms") == 0) {
            req->stepDelayMs = atoi(value);
        } else {
            fprintf(stderr, "未知参数: %s\n", arg);
            return false;
        }
    }

    if (req->serverAddress == NULL || req->rtspSessionUrl == NULL ||
        !hasRiKey || !hasRiKeyId ||
        req->width <= 0 || req->height <= 0 || req->fps <= 0 ||
        req->stepDelayMs <= 0) {
        return false;
    }
    return true;
}

static void printPlan(void) {
    printStepHeader(1, "relative-mouse", "LiSendMouseMoveEvent", "0x07", "+150,0 / -150,0");
    printStepHeader(2, "absolute-mouse", "LiSendMousePositionEvent", "0x05", "100,100 / width-100,height-100");
    printStepHeader(3, "mouse-buttons", "LiSendMouseButtonEvent", "0x08/0x09", "left,middle,right");
    printStepHeader(4, "side-buttons", "LiSendMouseButtonEvent", "0x08/0x09", "X1,X2");
    printStepHeader(5, "vertical-scroll", "LiSendScrollEvent/LiSendHighResScrollEvent", "0x0A", "+1,-1,+120,-120");
    printStepHeader(6, "horizontal-scroll", "LiSendHighResHScrollEvent", "0x55000001", "+120,-120");
    printStepHeader(7, "keyboard", "LiSendKeyboardEvent", "0x03/0x04", "A,Shift+A");
    printStepHeader(8, "touch", "LiSendTouchEvent", "0x55000002", "hover,down,move,up");
    printStepHeader(9, "pen", "LiSendPenEvent", "0x55000003", "hover,down,move,up");
}

static Outcome runStep(int index, const ProbeRequest *req, const char **reason) {
    int delay = req->stepDelayMs;
    *reason = NULL;
    switch (index) {
        case 1:
            printStepHeader(1, "relative-mouse", "LiSendMouseMoveEvent", "0x07",
                            "+150,0 / -150,0");
            return classify(sendRelativeMouse(delay), 0);
        case 2:
            printStepHeader(2, "absolute-mouse", "LiSendMousePositionEvent", "0x05",
                            "100,100 / width-100,height-100");
            return classify(sendAbsoluteMouse(req->width, req->height, delay), 0);
        case 3:
            printStepHeader(3, "mouse-buttons", "LiSendMouseButtonEvent", "0x08/0x09",
                            "left,middle,right");
            return classify(sendButtonBatch(delay), 0);
        case 4:
            printStepHeader(4, "side-buttons", "LiSendMouseButtonEvent", "0x08/0x09",
                            "X1,X2");
            return classify(sendSideButtons(delay), 0);
        case 5:
            printStepHeader(5, "vertical-scroll",
                            "LiSendScrollEvent/LiSendHighResScrollEvent", "0x0A",
                            "+1,-1,+120,-120");
            return classify(sendVerticalScroll(delay), 0);
        case 6:
            printStepHeader(6, "horizontal-scroll", "LiSendHighResHScrollEvent",
                            "0x55000001", "+120,-120");
            return classify(sendHorizontalScroll(delay), 0);
        case 7:
            printStepHeader(7, "keyboard", "LiSendKeyboardEvent", "0x03/0x04",
                            "A,Shift+A");
            return classify(sendKeyboard(delay), 0);
        case 8: {
            printStepHeader(8, "touch", "LiSendTouchEvent", "0x55000002",
                            "hover,down,move,up");
            if ((LiGetHostFeatureFlags() & LI_FF_PEN_TOUCH_EVENTS) == 0) {
                *reason = "host feature flag 不支持";
                return OUTCOME_UNSUPPORTED;
            }
            return classify(sendTouch(delay), 0);
        }
        case 9: {
            printStepHeader(9, "pen", "LiSendPenEvent", "0x55000003",
                            "hover,down,move,up");
            if ((LiGetHostFeatureFlags() & LI_FF_PEN_TOUCH_EVENTS) == 0) {
                *reason = "host feature flag 不支持";
                return OUTCOME_UNSUPPORTED;
            }
            return classify(sendPen(delay), 0);
        }
        default:
            return OUTCOME_FAIL;
    }
}

int main(int argc, char **argv) {
    ProbeRequest req;
    if (!parseArgs(argc, argv, &req)) {
        usage(argv[0]);
        return 2;
    }

    printf("launch: external (curl) session=%s\n", req.rtspSessionUrl);
    if (req.dryRun) {
        printPlan();
        return 0;
    }

    SERVER_INFORMATION serverInfo;
    LiInitializeServerInformation(&serverInfo);
    serverInfo.address = req.serverAddress;
    serverInfo.serverInfoAppVersion = PROBE_APP_VERSION;
    serverInfo.serverInfoGfeVersion = "Sunshine";
    serverInfo.rtspSessionUrl = req.rtspSessionUrl;
    serverInfo.serverCodecModeSupport = SCM_H264;

    STREAM_CONFIGURATION config;
    LiInitializeStreamConfiguration(&config);
    config.width = req.width;
    config.height = req.height;
    config.fps = req.fps;
    config.bitrate = 20000;
    config.packetSize = 1024;
    config.streamingRemotely = STREAM_CFG_LOCAL;
    config.audioConfiguration = AUDIO_CONFIGURATION_STEREO;
    config.supportedVideoFormats = VIDEO_FORMAT_H264;
    config.clientRefreshRateX100 = req.fps * 100;
    config.encryptionFlags = ENCFLG_NONE;
    memcpy(config.remoteInputAesKey, req.riKey, sizeof(req.riKey));
    memset(config.remoteInputAesIv, 0, sizeof(config.remoteInputAesIv));
    config.remoteInputAesIv[0] = (char)((req.riKeyId >> 24) & 0xFF);
    config.remoteInputAesIv[1] = (char)((req.riKeyId >> 16) & 0xFF);
    config.remoteInputAesIv[2] = (char)((req.riKeyId >> 8) & 0xFF);
    config.remoteInputAesIv[3] = (char)(req.riKeyId & 0xFF);

    CONNECTION_LISTENER_CALLBACKS callbacks;
    LiInitializeConnectionCallbacks(&callbacks);
    callbacks.stageStarting = clStageStarting;
    callbacks.stageComplete = clStageComplete;
    callbacks.stageFailed = clStageFailed;
    callbacks.connectionStarted = clConnectionStarted;
    callbacks.connectionTerminated = clConnectionTerminated;
    callbacks.logMessage = clLogMessage;

    int rc = LiStartConnection(&serverInfo, &config, &callbacks, NULL, NULL, NULL, 0, NULL, 0);
    if (rc != 0 || !g_connectionStarted) {
        fprintf(stderr, "PROBE_CONNECT_FAILED: LiStartConnection rc=%d stageError=%d\n",
                rc, g_connectionError);
        if (rc == 0) {
            LiStopConnection();
        }
        return 3;
    }

    int exitCode = 0;
    for (int index = 1; index <= 9; index++) {
        const char *reason = NULL;
        Outcome outcome = runStep(index, &req, &reason);
        if (outcome == OUTCOME_FAIL) {
            printStepResult(index, OUTCOME_FAIL,
                            (reason != NULL) ? reason : "发送接口返回失败");
            exitCode = 4;
            for (int skipped = index + 1; skipped <= 9; skipped++) {
                printStepSkipped(skipped);
            }
            break;
        }
        printStepResult(index, outcome, reason);
    }

    LiStopConnection();
    return exitCode;
}
