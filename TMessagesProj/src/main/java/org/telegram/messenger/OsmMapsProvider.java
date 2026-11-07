package org.telegram.messenger;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Point;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.util.Consumer;

import org.osmdroid.api.IGeoPoint;
import org.osmdroid.events.MapListener;
import org.osmdroid.events.ScrollEvent;
import org.osmdroid.events.ZoomEvent;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.MyLocationNewOverlay;
import org.osmdroid.views.overlay.Polygon;

import java.util.ArrayList;
import java.util.List;

/**
 * osmdroid implementation of the map layer used by the location screens.
 * The map UI itself stays the upstream one; only the map engine is different.
 */
public class OsmMapsProvider implements IMapsProvider {

    private static final int CIRCLE_POINTS = 64;

    private Context context;

    private Context getContext() {
        return context != null ? context : ApplicationLoader.applicationContext;
    }

    @Override
    public void initializeMaps(Context context) {
        this.context = context;
        org.osmdroid.config.Configuration.getInstance().setUserAgentValue(context.getPackageName());
    }

    @Override
    public IMapView onCreateMapView(Context context) {
        this.context = context;
        return new OsmMapView(context);
    }

    @Override
    public IMarkerOptions onCreateMarkerOptions() {
        return new OsmMarkerOptions(this);
    }

    @Override
    public ICircleOptions onCreateCircleOptions() {
        return new OsmCircleOptions();
    }

    @Override
    public ILatLngBoundsBuilder onCreateLatLngBoundsBuilder() {
        return new OsmLatLngBoundsBuilder();
    }

    @Override
    public ICameraUpdate newCameraUpdateLatLng(LatLng latLng) {
        return new OsmCameraUpdate(latLng, 0);
    }

    @Override
    public ICameraUpdate newCameraUpdateLatLngZoom(LatLng latLng, float zoom) {
        return new OsmCameraUpdate(latLng, zoom);
    }

    @Override
    public ICameraUpdate newCameraUpdateLatLngBounds(ILatLngBounds bounds, int padding) {
        return new OsmCameraUpdate(bounds, padding);
    }

    @Override
    public IMapStyleOptions loadRawResourceStyle(Context context, int resId) {
        return null;
    }

    @Override
    public String getMapsAppPackageName() {
        return "org.osmdroid";
    }

    @Override
    public int getInstallMapsString() {
        return 0;
    }

    private static GeoPoint toGeoPoint(LatLng latLng) {
        return new GeoPoint(latLng.latitude, latLng.longitude);
    }

    private static LatLng toLatLng(IGeoPoint point) {
        return new LatLng(point.getLatitude(), point.getLongitude());
    }

    private static final class OsmCameraUpdate implements ICameraUpdate {
        final LatLng latLng;
        final float zoom;
        final ILatLngBounds bounds;
        final int padding;

        OsmCameraUpdate(LatLng latLng, float zoom) {
            this.latLng = latLng;
            this.zoom = zoom;
            this.bounds = null;
            this.padding = 0;
        }

        OsmCameraUpdate(ILatLngBounds bounds, int padding) {
            this.latLng = null;
            this.zoom = 0;
            this.bounds = bounds;
            this.padding = padding;
        }
    }

    private static final class OsmLatLngBounds implements ILatLngBounds {
        final BoundingBox box;

        OsmLatLngBounds(BoundingBox box) {
            this.box = box;
        }

        @Override
        public LatLng getCenter() {
            return toLatLng(box.getCenter());
        }
    }

    private static final class OsmLatLngBoundsBuilder implements ILatLngBoundsBuilder {
        private double north = -Double.MAX_VALUE, east = -Double.MAX_VALUE;
        private double south = Double.MAX_VALUE, west = Double.MAX_VALUE;

        @Override
        public ILatLngBoundsBuilder include(LatLng latLng) {
            north = Math.max(north, latLng.latitude);
            east = Math.max(east, latLng.longitude);
            south = Math.min(south, latLng.latitude);
            west = Math.min(west, latLng.longitude);
            return this;
        }

        @Override
        public ILatLngBounds build() {
            return new OsmLatLngBounds(new BoundingBox(north, east, south, west));
        }
    }

    private static final class OsmMarkerOptions implements IMarkerOptions {
        private final OsmMapsProvider provider;
        private LatLng position;
        private Bitmap bitmap;
        private int iconResId;
        private float anchorU, anchorV;
        private String title, snippet;
        private boolean flat;

        OsmMarkerOptions(OsmMapsProvider provider) {
            this.provider = provider;
        }

        @Override
        public IMarkerOptions position(LatLng latLng) {
            position = latLng;
            return this;
        }

        @Override
        public IMarkerOptions icon(Bitmap bitmap) {
            this.bitmap = bitmap;
            this.iconResId = 0;
            return this;
        }

        @Override
        public IMarkerOptions icon(int resId) {
            this.iconResId = resId;
            this.bitmap = null;
            return this;
        }

        @Override
        public IMarkerOptions anchor(float lat, float lng) {
            anchorU = lat;
            anchorV = lng;
            return this;
        }

        @Override
        public IMarkerOptions title(String title) {
            this.title = title;
            return this;
        }

        @Override
        public IMarkerOptions snippet(String snippet) {
            this.snippet = snippet;
            return this;
        }

        @Override
        public IMarkerOptions flat(boolean flat) {
            this.flat = flat;
            return this;
        }
    }

    private static final class OsmCircleOptions implements ICircleOptions {
        private LatLng center;
        private double radius;
        private int strokeColor = 0xff000000, fillColor = 0x20000000, strokeWidth = 1;

        @Override
        public ICircleOptions center(LatLng latLng) {
            center = latLng;
            return this;
        }

        @Override
        public ICircleOptions radius(double radius) {
            this.radius = radius;
            return this;
        }

        @Override
        public ICircleOptions strokeColor(int color) {
            strokeColor = color;
            return this;
        }

        @Override
        public ICircleOptions fillColor(int color) {
            fillColor = color;
            return this;
        }

        @Override
        public ICircleOptions strokePattern(List<PatternItem> patternItems) {
            return this;
        }

        @Override
        public ICircleOptions strokeWidth(int width) {
            strokeWidth = width;
            return this;
        }
    }

    private static final class OsmCircle implements ICircle {
        private final MapView mapView;
        private final Polygon polygon = new Polygon();
        private LatLng center;
        private double radius;
        private int strokeColor = 0xff000000, fillColor = 0x20000000, strokeWidth = 1;

        OsmCircle(MapView mapView, OsmCircleOptions options) {
            this.mapView = mapView;
            center = options.center;
            radius = options.radius;
            strokeColor = options.strokeColor;
            fillColor = options.fillColor;
            strokeWidth = options.strokeWidth;
            polygon.getOutlinePaint().setColor(strokeColor);
            polygon.getFillPaint().setColor(fillColor);
            polygon.setStrokeWidth(strokeWidth);
            polygon.setPoints(circlePoints(center, radius));
            mapView.getOverlays().add(polygon);
            mapView.invalidate();
        }

        private static List<GeoPoint> circlePoints(LatLng center, double radius) {
            final ArrayList<GeoPoint> points = new ArrayList<>(CIRCLE_POINTS);
            if (center == null) {
                return points;
            }
            final double latR = Math.toRadians(center.latitude);
            final double metersPerDegLat = 111320d;
            final double metersPerDegLon = 111320d * Math.cos(latR);
            for (int i = 0; i < CIRCLE_POINTS; i++) {
                final double angle = 2 * Math.PI * i / CIRCLE_POINTS;
                points.add(new GeoPoint(
                        center.latitude + Math.sin(angle) * radius / metersPerDegLat,
                        center.longitude + Math.cos(angle) * radius / metersPerDegLon
                ));
            }
            return points;
        }

        private void update() {
            polygon.getOutlinePaint().setColor(strokeColor);
            polygon.getFillPaint().setColor(fillColor);
            polygon.setStrokeWidth(strokeWidth);
            polygon.setPoints(circlePoints(center, radius));
            mapView.invalidate();
        }

        @Override
        public void setStrokeColor(int color) {
            strokeColor = color;
            update();
        }

        @Override
        public void setFillColor(int color) {
            fillColor = color;
            update();
        }

        @Override
        public void setRadius(double radius) {
            this.radius = radius;
            update();
        }

        @Override
        public double getRadius() {
            return radius;
        }

        @Override
        public void setCenter(LatLng latLng) {
            center = latLng;
            update();
        }

        @Override
        public void remove() {
            mapView.getOverlays().remove(polygon);
            mapView.invalidate();
        }
    }

    private static final class OsmMarker implements IMarker {
        private final Marker marker;
        private final MapView mapView;
        private Object tag;

        OsmMarker(MapView mapView, Marker marker) {
            this.mapView = mapView;
            this.marker = marker;
        }

        @Override
        public Object getTag() {
            return tag;
        }

        @Override
        public void setTag(Object tag) {
            this.tag = tag;
        }

        @Override
        public LatLng getPosition() {
            final IGeoPoint point = marker.getPosition();
            return point == null ? null : toLatLng(point);
        }

        @Override
        public void setPosition(LatLng latLng) {
            marker.setPosition(toGeoPoint(latLng));
            mapView.invalidate();
        }

        @Override
        public void setRotation(int rotation) {
            marker.setRotation(rotation);
            mapView.invalidate();
        }

        @Override
        public void setIcon(Bitmap bitmap) {
            if (bitmap == null) {
                marker.setIcon(null);
            } else {
                marker.setIcon(new BitmapDrawable(getResources(), bitmap));
            }
            mapView.invalidate();
        }

        @Override
        public void setIcon(int resId) {
            final Drawable drawable = ContextCompat.getDrawable(ApplicationLoader.applicationContext, resId);
            marker.setIcon(drawable);
            mapView.invalidate();
        }

        @Override
        public void remove() {
            mapView.getOverlays().remove(marker);
            mapView.invalidate();
        }

        private static android.content.res.Resources getResources() {
            return ApplicationLoader.applicationContext.getResources();
        }
    }

    private static final class OsmMap implements IMap {
        private final OsmMapsProvider provider;
        private final OsmMapView mapView;
        private final MapView map;
        private Runnable onCameraIdle, onCameraMove, onMapLoaded;
        private OnCameraMoveStartedListener onCameraMoveStarted;
        private OnMarkerClickListener onMarkerClickListener;
        private ILocationServiceProvider.ILocationListener locationListener;
        private MyLocationNewOverlay myLocationOverlay;

        OsmMap(OsmMapsProvider provider, OsmMapView mapView) {
            this.provider = provider;
            this.mapView = mapView;
            this.map = mapView;
        }

        private void applyCamera(OsmCameraUpdate update, boolean animate, ICancelableCallback callback) {
            if (update.bounds != null) {
                final BoundingBox box;
                if (update.bounds instanceof OsmLatLngBounds) {
                    box = ((OsmLatLngBounds) update.bounds).box;
                } else {
                    box = null;
                }
                if (box != null) {
                    map.zoomToBoundingBox(box, animate, update.padding);
                }
            } else if (update.latLng != null) {
                if (animate) {
                    map.getController().animateTo(toGeoPoint(update.latLng));
                } else {
                    map.getController().setCenter(toGeoPoint(update.latLng));
                }
                if (update.zoom > 0) {
                    if (animate) {
                        map.getController().setZoom(update.zoom);
                    } else {
                        map.getController().setZoom(update.zoom);
                    }
                }
            }
            map.invalidate();
            if (callback != null) {
                callback.onFinish();
            }
            notifyIdle();
        }

        private void notifyIdle() {
            if (onCameraIdle != null) {
                onCameraIdle.run();
            }
        }

        @Override
        public void setMapType(int mapType) {
            map.setTileSource(TileSourceFactory.MAPNIK);
        }

        @Override
        public void animateCamera(ICameraUpdate update) {
            applyCamera((OsmCameraUpdate) update, true, null);
        }

        @Override
        public void animateCamera(ICameraUpdate update, ICancelableCallback callback) {
            applyCamera((OsmCameraUpdate) update, true, callback);
        }

        @Override
        public void animateCamera(ICameraUpdate update, int duration, ICancelableCallback callback) {
            applyCamera((OsmCameraUpdate) update, true, callback);
        }

        @Override
        public void moveCamera(ICameraUpdate update) {
            applyCamera((OsmCameraUpdate) update, false, null);
        }

        @Override
        public float getMaxZoomLevel() {
            return (float) map.getMaxZoomLevel();
        }

        @Override
        public float getMinZoomLevel() {
            return (float) map.getMinZoomLevel();
        }

        @SuppressLint("MissingPermission")
        @Override
        public void setMyLocationEnabled(boolean enabled) {
            if (enabled) {
                if (myLocationOverlay == null) {
                    try {
                        myLocationOverlay = new MyLocationNewOverlay(map);
                        myLocationOverlay.enableMyLocation();
                        map.getOverlays().add(myLocationOverlay);
                    } catch (Throwable ignore) {
                    }
                }
            } else if (myLocationOverlay != null) {
                myLocationOverlay.disableMyLocation();
                map.getOverlays().remove(myLocationOverlay);
                myLocationOverlay = null;
            }
            map.invalidate();
        }

        @Override
        public IUISettings getUiSettings() {
            return new IUISettings() {
                @Override
                public void setZoomControlsEnabled(boolean enabled) {
                    map.setBuiltInZoomControls(enabled);
                }

                @Override
                public void setMyLocationButtonEnabled(boolean enabled) {
                }

                @Override
                public void setCompassEnabled(boolean enabled) {
                }
            };
        }

        @Override
        public void setOnCameraIdleListener(Runnable callback) {
            onCameraIdle = callback;
        }

        @Override
        public void setOnCameraMoveStartedListener(OnCameraMoveStartedListener listener) {
            onCameraMoveStarted = listener;
        }

        @Override
        public CameraPosition getCameraPosition() {
            final IGeoPoint center = map.getMapCenter();
            return new CameraPosition(toLatLng(center), (float) map.getZoomLevelDouble());
        }

        @Override
        public void setOnMapLoadedCallback(Runnable callback) {
            onMapLoaded = callback;
            if (callback != null) {
                map.post(callback);
            }
        }

        @Override
        public IProjection getProjection() {
            return latLng -> {
                final Point point = new Point();
                map.getProjection().toPixels(toGeoPoint(latLng), point);
                return point;
            };
        }

        @Override
        public void setPadding(int left, int top, int right, int bottom) {
            map.setMapCenterOffset((left - right) / 2, (top - bottom) / 2);
        }

        @Override
        public void setMapStyle(IMapStyleOptions style) {
            map.invalidate();
        }

        @Override
        public IMarker addMarker(IMarkerOptions options) {
            final OsmMarkerOptions o = (OsmMarkerOptions) options;
            final Marker marker = new Marker(map);
            if (o.position != null) {
                marker.setPosition(toGeoPoint(o.position));
            }
            if (o.bitmap != null) {
                marker.setIcon(new BitmapDrawable(ApplicationLoader.applicationContext.getResources(), o.bitmap));
            } else if (o.iconResId != 0) {
                marker.setIcon(ContextCompat.getDrawable(ApplicationLoader.applicationContext, o.iconResId));
            }
            marker.setAnchor(o.anchorU, o.anchorV);
            marker.setTitle(o.title);
            marker.setSnippet(o.snippet);
            marker.setFlat(o.flat);
            marker.setOnMarkerClickListener((m, mv) -> onMarkerClickListener != null && onMarkerClickListener.onClick(new OsmMarker(map, m)));
            map.getOverlays().add(marker);
            map.invalidate();
            return new OsmMarker(map, marker);
        }

        @Override
        public void setOnMyLocationChangeListener(Consumer<Location> callback) {
            if (locationListener != null) {
                ApplicationLoader.getLocationServiceProvider().removeLocationUpdates(locationListener);
            }
            locationListener = location -> callback.accept(location);
            final ILocationServiceProvider.ILocationRequest request = ApplicationLoader.getLocationServiceProvider().onCreateLocationRequest();
            ApplicationLoader.getLocationServiceProvider().requestLocationUpdates(request, locationListener);
        }

        @Override
        public void setOnMarkerClickListener(OnMarkerClickListener listener) {
            onMarkerClickListener = listener;
        }

        @Override
        public void setOnCameraMoveListener(Runnable callback) {
            onCameraMove = callback;
            map.addMapListener(new MapListener() {
                @Override
                public boolean onScroll(ScrollEvent event) {
                    if (onCameraMoveStarted != null) {
                        onCameraMoveStarted.onCameraMoveStarted(OnCameraMoveStartedListener.REASON_GESTURE);
                    }
                    if (onCameraMove != null) {
                        onCameraMove.run();
                    }
                    if (onCameraIdle != null) {
                        map.postDelayed(onCameraIdle, 300);
                    }
                    return false;
                }

                @Override
                public boolean onZoom(ZoomEvent event) {
                    if (onCameraMoveStarted != null) {
                        onCameraMoveStarted.onCameraMoveStarted(OnCameraMoveStartedListener.REASON_GESTURE);
                    }
                    if (onCameraMove != null) {
                        onCameraMove.run();
                    }
                    if (onCameraIdle != null) {
                        map.postDelayed(onCameraIdle, 300);
                    }
                    return false;
                }
            });
        }

        @Override
        public ICircle addCircle(ICircleOptions options) {
            return new OsmCircle(map, (OsmCircleOptions) options);
        }
    }

    private static final class OsmMapView extends MapView implements IMapView {
        private ITouchInterceptor dispatchInterceptor, interceptInterceptor;

        OsmMapView(Context context) {
            super(context);
            setTileSource(TileSourceFactory.MAPNIK);
            setMultiTouchControls(true);
            setBuiltInZoomControls(false);
            setUseDataConnection(true);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent ev) {
            if (dispatchInterceptor != null) {
                return dispatchInterceptor.onInterceptTouchEvent(ev, this::superDispatchTouchEvent);
            }
            return super.dispatchTouchEvent(ev);
        }

        private boolean superDispatchTouchEvent(MotionEvent ev) {
            return super.dispatchTouchEvent(ev);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            if (interceptInterceptor != null) {
                return interceptInterceptor.onInterceptTouchEvent(ev, this::superOnInterceptTouchEvent);
            }
            return super.onInterceptTouchEvent(ev);
        }

        private boolean superOnInterceptTouchEvent(MotionEvent ev) {
            return super.onInterceptTouchEvent(ev);
        }

        @Override
        public View getView() {
            return this;
        }

        @Override
        public void getMapAsync(Consumer<IMap> callback) {
            callback.accept(new OsmMap((OsmMapsProvider) ApplicationLoader.getMapsProvider(), this));
        }

        @Override
        public void onResume() {
            super.onResume();
        }

        @Override
        public void onPause() {
            super.onPause();
        }

        @Override
        public void onCreate(Bundle savedInstance) {
        }

        @Override
        public void onDestroy() {
            onDetach();
        }

        @Override
        public void onLowMemory() {
            super.onLowMemory();
        }

        @Override
        public void setOnDispatchTouchEventInterceptor(ITouchInterceptor touchInterceptor) {
            dispatchInterceptor = touchInterceptor;
        }

        @Override
        public void setOnInterceptTouchEventInterceptor(ITouchInterceptor touchInterceptor) {
            interceptInterceptor = touchInterceptor;
        }

        @Override
        public void setOnLayoutListener(Runnable callback) {
            addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> callback.run());
        }
    }
}
