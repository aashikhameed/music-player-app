// JNI bridge: a WKWebView placed inside the app window, over the Compose video screen.
#import <Cocoa/Cocoa.h>
#import <WebKit/WebKit.h>
#include <jni.h>

static WKWebView *web;
static NSRect frameTopLeft; // points, origin at the window's top-left (same as Compose dp)
static BOOL visible;
static NSMutableArray<NSString *> *events;

// Mouse events pass through to the app: the player is controlled only from the player bar.
@interface PassiveWebView : WKWebView
@end
@implementation PassiveWebView
- (NSView *)hitTest:(NSPoint)point { return nil; }
@end

@interface VideoMessages : NSObject <WKScriptMessageHandler>
@end
@implementation VideoMessages
- (void)userContentController:(WKUserContentController *)c didReceiveScriptMessage:(WKScriptMessage *)m {
    @synchronized(events) { [events addObject:[m.body description]]; }
}
@end

static void layoutWeb(void) {
    NSView *content = web.window.contentView;
    if (!content) return;
    NSRect f = frameTopLeft;
    if (!content.isFlipped) f.origin.y = content.bounds.size.height - f.origin.y - f.size.height;
    web.frame = [web.superview convertRect:f fromView:content];
    web.alphaValue = visible ? 1 : 0; // not hidden: WebKit suspends playback in hidden views
}

static void closeWeb(void) {
    if (!web) return;
    [web.configuration.userContentController removeScriptMessageHandlerForName:@"app"];
    [web loadHTMLString:@"" baseURL:nil];
    [web removeFromSuperview];
    web = nil;
}

static NSString *string(JNIEnv *env, jstring s) {
    const jchar *chars = (*env)->GetStringChars(env, s, NULL);
    NSString *out = [NSString stringWithCharacters:chars length:(*env)->GetStringLength(env, s)];
    (*env)->ReleaseStringChars(env, s, chars);
    return out;
}

#define API(ret, name) JNIEXPORT ret JNICALL Java_com_aashik_music_desktop_video_NativeVideo_##name

API(void, load)(JNIEnv *env, jobject self, jstring html, jstring baseUrl) {
    NSString *page = string(env, html), *base = string(env, baseUrl);
    static dispatch_once_t once;
    dispatch_once(&once, ^{ events = [NSMutableArray new]; });
    dispatch_async(dispatch_get_main_queue(), ^{
        closeWeb();
        @synchronized(events) { [events removeAllObjects]; }
        NSWindow *window = nil;
        for (NSWindow *w in NSApp.windows) if (w.isVisible && [w.title isEqualToString:@"Music"]) window = w;
        if (!window) return;
        WKWebViewConfiguration *config = [WKWebViewConfiguration new];
        config.mediaTypesRequiringUserActionForPlayback = WKAudiovisualMediaTypeNone;
        [config.userContentController addScriptMessageHandler:[VideoMessages new] name:@"app"];
        web = [[PassiveWebView alloc] initWithFrame:NSZeroRect configuration:config];
        // A sibling above the content view: AWT draws into its own layer, which would cover a subview of it.
        NSView *content = window.contentView;
        [content.superview addSubview:web positioned:NSWindowAbove relativeTo:content];
        layoutWeb();
        [web loadHTMLString:page baseURL:[NSURL URLWithString:base]];
    });
}

API(void, eval)(JNIEnv *env, jobject self, jstring js) {
    NSString *script = string(env, js);
    dispatch_async(dispatch_get_main_queue(), ^{ [web evaluateJavaScript:script completionHandler:nil]; });
}

API(void, setFrame)(JNIEnv *env, jobject self, jdouble x, jdouble y, jdouble w, jdouble h) {
    dispatch_async(dispatch_get_main_queue(), ^{ frameTopLeft = NSMakeRect(x, y, w, h); layoutWeb(); });
}

API(void, setVisible)(JNIEnv *env, jobject self, jboolean show) {
    dispatch_async(dispatch_get_main_queue(), ^{ visible = show; layoutWeb(); });
}

API(void, close)(JNIEnv *env, jobject self) {
    dispatch_async(dispatch_get_main_queue(), ^{ closeWeb(); });
}

// Player events since the last call, one per line.
API(jstring, poll)(JNIEnv *env, jobject self) {
    NSString *out = @"";
    if (events) @synchronized(events) { out = [events componentsJoinedByString:@"\n"]; [events removeAllObjects]; }
    return (*env)->NewStringUTF(env, out.UTF8String);
}
