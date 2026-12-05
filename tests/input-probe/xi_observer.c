// 临时观测器：通过 XI2 raw events 记录全设备输入，不依赖窗口焦点。
// 临时验证用，不作为产品运行时代码。

#include <X11/Xlib.h>
#include <X11/extensions/XInput2.h>
#include <stdio.h>
#include <stdlib.h>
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
    int xiOpcode = 0, event = 0, error = 0;
    if (!XQueryExtension(display, "XInputExtension", &xiOpcode, &event, &error)) {
        fprintf(stderr, "no XInputExtension\n");
        return 2;
    }
    int major = 2, minor = 2;
    XIQueryVersion(display, &major, &minor);

    int deviceCount = 0;
    XIDeviceInfo *devices = XIQueryDevice(display, XIAllDevices, &deviceCount);
    for (int i = 0; i < deviceCount; i++) {
        printf("%.6f device id=%d use=%d name=%s\n", nowSec(),
               devices[i].deviceid, devices[i].use, devices[i].name);
    }
    fflush(stdout);

    unsigned char bits[XIMaskLen(XI_LASTEVENT)] = {0};
    XIEventMask mask;
    mask.deviceid = XIAllMasterDevices;
    mask.mask_len = sizeof(bits);
    mask.mask = bits;
    XISetMask(bits, XI_RawMotion);
    XISetMask(bits, XI_RawButtonPress);
    XISetMask(bits, XI_RawButtonRelease);
    XISetMask(bits, XI_RawKeyPress);
    XISetMask(bits, XI_RawKeyRelease);
    XISelectEvents(display, DefaultRootWindow(display), &mask, 1);
    XFlush(display);
    printf("%.6f observer ready\n", nowSec());
    fflush(stdout);

    int eventCount = 0;
    double end = nowSec() + seconds;
    while (nowSec() < end) {
        while (XPending(display)) {
            XEvent ev;
            XNextEvent(display, &ev);
            if (ev.xcookie.type != GenericEvent || ev.xcookie.extension != xiOpcode ||
                !XGetEventData(display, &ev.xcookie)) {
                continue;
            }
            XIRawEvent *raw = (XIRawEvent *)ev.xcookie.data;
            const char *name = "?";
            switch (raw->evtype) {
                case XI_RawMotion: name = "RawMotion"; break;
                case XI_RawButtonPress: name = "RawButtonPress"; break;
                case XI_RawButtonRelease: name = "RawButtonRelease"; break;
                case XI_RawKeyPress: name = "RawKeyPress"; break;
                case XI_RawKeyRelease: name = "RawKeyRelease"; break;
            }
            if (raw->evtype == XI_RawMotion) {
                double dx = (raw->valuators.mask_len > 0 && XIMaskIsSet(raw->valuators.mask, 0))
                                ? raw->valuators.values[0] : 0.0;
                double dy = (raw->valuators.mask_len > 0 && XIMaskIsSet(raw->valuators.mask, 1))
                                ? raw->valuators.values[1] : 0.0;
                printf("%.6f type=%s device=%d source=%d dx=%.2f dy=%.2f\n", nowSec(), name,
                       raw->deviceid, raw->sourceid, dx, dy);
            } else {
                printf("%.6f type=%s device=%d source=%d detail=%d\n", nowSec(), name,
                       raw->deviceid, raw->sourceid, raw->detail);
            }
            fflush(stdout);
            eventCount++;
            XFreeEventData(display, &ev.xcookie);
        }
        usleep(3000);
    }
    printf("%.6f observer done events=%d\n", nowSec(), eventCount);
    fflush(stdout);
    XCloseDisplay(display);
    return 0;
}
