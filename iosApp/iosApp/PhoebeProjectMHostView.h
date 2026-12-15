#pragma once

#import <UIKit/UIKit.h>

NS_ASSUME_NONNULL_BEGIN

/// GLES projectM → CVPixelBuffer/IOSurface → CALayer.contents (no CPU readback).
@interface PhoebeProjectMHostView : UIView

- (instancetype)initWithFrame:(CGRect)frame;
- (void)setPresetPath:(nullable NSString *)path;
- (void)setPresetData:(nullable NSString *)data;
- (void)setPresetLocked:(BOOL)locked;
- (void)setPlaying:(BOOL)playing;
- (void)setSuspended:(BOOL)suspended;
- (void)addPcmSamples:(const float *)samples count:(NSInteger)count channels:(NSInteger)channels;
- (BOOL)isNativeReady;

/// Stop the render loop and free the GL context + projectM instance. Idempotent,
/// and permanent — the view is inert afterwards. Callers must invoke this when the
/// host leaves the view hierarchy; `dealloc` alone is not a reliable teardown point
/// for a view that UIKit may still be holding in an autorelease pool.
- (void)shutdown;

@end

NS_ASSUME_NONNULL_END
