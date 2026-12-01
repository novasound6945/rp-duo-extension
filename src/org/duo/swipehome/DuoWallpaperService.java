package org.duo.swipehome;

import android.app.WallpaperColors;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

/**
 * Duo 기본 배경(검은 바탕 + 가운데 로고 + 아래 무늬)을 화면 크기·방향에 맞춰 직접 그리는 배경화면.
 *
 * 기본 정지 배경은 위 화면에서 늘 가로(1920x1080) 그림으로 그려진 뒤, 세로에서는 1.78배로 키워
 * 런처 페이지에 따라 옆으로 밀어 보여 준다. 그래서 세로에서는 가운데 로고가 잘리거나 안 보인다.
 * 이 서비스는 표면 크기가 바뀔 때마다 로고를 가운데, 무늬를 아래에 다시 그린다.
 *
 * 그림(wp_logo, wp_strip)은 공개 저장소에 넣지 않는다(res-local/ 에 두고 build.sh 가 있으면 함께 넣는다).
 * 그래서 이름으로 찾고(getIdentifier), 없으면 검은 바탕만 그린다. 컴파일은 그림 유무와 상관없다.
 */
public class DuoWallpaperService extends WallpaperService {
    @Override
    public Engine onCreateEngine() {
        return new DuoEngine();
    }

    class DuoEngine extends Engine {
        private Bitmap logo;
        private Bitmap strip;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);

        @Override
        public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            setOffsetNotificationsEnabled(false);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            logo = load("wp_logo", o);
            strip = load("wp_strip", o);
        }

        /** 이름으로 찾은 drawable 그림. 빌드에 없으면 null. */
        Bitmap load(String name, BitmapFactory.Options o) {
            int id = getResources().getIdentifier(name, "drawable", getPackageName());
            if (id == 0) return null;
            try {
                return BitmapFactory.decodeResource(getResources(), id, o);
            } catch (RuntimeException e) {
                return null;
            }
        }

        @Override
        public WallpaperColors onComputeColors() {
            return logo != null ? WallpaperColors.fromBitmap(logo)
                    : new WallpaperColors(Color.valueOf(Color.BLACK), null, null);
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int w, int h) {
            super.onSurfaceChanged(holder, format, w, h);
            draw(holder, w, h);
        }

        @Override
        public void onSurfaceRedrawNeeded(SurfaceHolder holder) {
            Rect f = holder.getSurfaceFrame();
            draw(holder, f.width(), f.height());
        }

        @Override
        public void onVisibilityChanged(boolean visible) {
            if (visible) {
                SurfaceHolder holder = getSurfaceHolder();
                Rect f = holder.getSurfaceFrame();
                draw(holder, f.width(), f.height());
            }
        }

        private void draw(SurfaceHolder holder, int w, int h) {
            if (w <= 0 || h <= 0) return;
            Canvas c = null;
            try {
                c = holder.lockCanvas();
                if (c == null) return;
                c.drawColor(Color.BLACK);
                // 원본(1920x1080)에서의 크기를 짧은 변 기준으로 맞춘다.
                float s = Math.min(w, h) / 1080f;
                if (strip != null) {
                    float sw = strip.getWidth() * s;
                    float sh = strip.getHeight() * s;
                    for (float x = 0; x < w && sw > 0; x += sw) {
                        c.drawBitmap(strip, null, new RectF(x, h - sh, x + sw, h), paint);
                    }
                }
                if (logo != null) {
                    float lw = logo.getWidth() * s;
                    float lh = logo.getHeight() * s;
                    c.drawBitmap(logo, null,
                            new RectF((w - lw) / 2f, (h - lh) / 2f, (w + lw) / 2f, (h + lh) / 2f), paint);
                }
            } catch (Exception ignored) {
            } finally {
                if (c != null) {
                    try { holder.unlockCanvasAndPost(c); } catch (Exception ignored) { }
                }
            }
        }
    }
}
