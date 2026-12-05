// 临时观测器：轮询 X 服务器的全局指针/按键状态，不依赖窗口焦点。
// 临时验证用，不作为产品运行时代码。

#include <X11/Xlib.h>
#include <X11/extensions/XInput2.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <unistd.h>

static double nowSec(void) {
    struct timespec ts;
    clock_gettime(CLOCK_REALTIME, &ts);
    return (double)ts.tv_sec + (double)ts.tv_nsec / 1e9;
}

int main(int argc, char **argv) {
    int seconds = (argc > 1) ? atoi(argv[1]) : 20;
    Display *display = XOpenDisplay(NULL);
    if (display == NULL) {
        fprintf(stderr, "cannot open display\n");
        return 2;
    }
    Window root = DefaultRootWindow(display);
    int deviceCount = 0;
    XIDeviceInfo *devices = XIQueryDevice(display, XIAllMasterDevices, &deviceCount);
    int pointerId = -1;
    for (int i = 0; i < deviceCount; i++) {
        if (devices[i].use == XIMasterPointer) {
            pointerId = devices[i].deviceid;
        }
    }
    if (pointerId < 0) {
        fprintf(stderr, "no master pointer\n");
        return 2;
    }

    unsigned char prevKeys[32];
    memset(prevKeys, 0, sizeof(prevKeys));
    int prevButtons = 0;
    double prevX = -1.0, prevY = -1.0;
    int first = 1;
    printf("%.6f observer ready pointer=%d\n", nowSec(), pointerId);
    fflush(stdout);

    double end = nowSec() + seconds;
    while (nowSec() < end) {
        unsigned char keys[32];
        XQueryKeymap(display, keys);
        if (!first) {
            for (int code = 0; code < 256; code++) {
                int oldBit = (prevKeys[code / 8] >> (code % 8)) & 1;
                int newBit = (keys[code / 8] >> (code % 8)) & 1;
                if (oldBit != newBit) {
                    printf("%.6f Key%s keycode=%d\n", nowSec(),
                           newBit ? "Down" : "Up", code);
                }
            }
        }
        memcpy(prevKeys, keys, sizeof(keys));

        Window rootRet = 0, childRet = 0;
        double rootX = 0.0, rootY = 0.0, winX = 0.0, winY = 0.0;
        XIButtonState buttonState;
        XIModifierState modifierState;
        XIGroupState groupState;
        XIQueryPointer(display, pointerId, root, &rootRet, &childRet,
                       &rootX, &rootY, &winX, &winY,
                       &buttonState, &modifierState, &groupState);
        int buttons = 0;
        for (int bit = 0; bit < buttonState.mask_len * 8; bit++) {
            if (XIMaskIsSet(buttonState.mask, bit)) {
                buttons |= (1 << bit);
            }
        }
        XFree(buttonState.mask);
        if (!first) {
            for (int bit = 1; bit < 16; bit++) {
                int oldBit = (prevButtons >> bit) & 1;
                int newBit = (buttons >> bit) & 1;
                if (oldBit != newBit) {
                    printf("%.6f Button%s button=%d\n", nowSec(),
                           newBit ? "Down" : "Up", bit);
                }
            }
            if (rootX != prevX || rootY != prevY) {
                printf("%.6f Motion x=%.1f y=%.1f\n", nowSec(), rootX, rootY);
            }
        }
        prevButtons = buttons;
        prevX = rootX;
        prevY = rootY;
        first = 0;
        fflush(stdout);
        usleep(5000);
    }
    XCloseDisplay(display);
    return 0;
}
