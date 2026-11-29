package org.telegram.messenger;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.PointF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.os.Bundle;
import android.text.Html;
import android.text.method.LinkMovementMethod;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.util.Consumer;

import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraUpdate;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapLibreMapOptions;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.expressions.Expression;
import org.maplibre.android.style.layers.FillLayer;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.Polygon;
import org.telegram.ui.ActionBar.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * MapLibre implementation of the map layer used by the location screens.
 * The map UI stays the upstream one; only the map engine is different.
 */
public class MapLibreMapsProvider implements IMapsProvider {

    static final String BRIGHT_STYLE = "https://tiles.openfreemap.org/styles/bright";
    static final String SATELLITE_STYLE_JSON = "{\n" +
            "  \"version\": 8,\n" +
            "  \"sources\": {\n" +
            "    \"esri\": {\n" +
            "      \"type\": \"raster\",\n" +
            "      \"tiles\": [\"https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}\"],\n" +
            "      \"tileSize\": 256,\n" +
            "      \"maxzoom\": 19\n" +
            "    }\n" +
            "  },\n" +
            "  \"layers\": [{ \"id\": \"esri\", \"type\": \"raster\", \"source\": \"esri\" }]\n" +
            "}";
    static final float MAX_ZOOM = 21f;

    static final String ATTRIBUTION_BRIGHT = "<a href=\"https://openfreemap.org/\">OpenFreeMap</a> <a href=\"https://www.openmaptiles.org/\">© OpenMapTiles</a> Data from <a href=\"https://www.openstreetmap.org/copyright\">OpenStreetMap</a>";
    static final String ATTRIBUTION_SATELLITE = "Powered by <a href=\"https://www.esri.com/\">Esri</a>";

    static final String SRC_MARKERS = "nemo_markers";
    static final String SRC_MARKERS_FLAT = "nemo_markers_flat";
    static final String SRC_CIRCLES = "nemo_circles";
    static final String LAYER_MARKERS = "nemo_markers_layer";
    static final String LAYER_MARKERS_FLAT = "nemo_markers_flat_layer";
    static final String LAYER_CIRCLES_FILL = "nemo_circles_fill_layer";
    static final String LAYER_CIRCLES_STROKE = "nemo_circles_stroke_layer";

    private static final AtomicLong markerIdCounter = new AtomicLong();
    private static final AtomicLong circleIdCounter = new AtomicLong();

    private Context context;

    @Override
    public void initializeMaps(Context context) {
        this.context = context;
        MapLibre.getInstance(context);
    }

    @Override
    public IMapView onCreateMapView(Context context) {
        this.context = context;
        return new MlMapView(context, this);
    }

    @Override
    public IMarkerOptions onCreateMarkerOptions() {
        return new MlMarkerOptions();
    }

    @Override
    public ICircleOptions onCreateCircleOptions() {
        return new MlCircleOptions();
    }

    @Override
    public ILatLngBoundsBuilder onCreateLatLngBoundsBuilder() {
        return new MlBoundsBuilder();
    }

    @Override
    public ICameraUpdate newCameraUpdateLatLng(LatLng latLng) {
        return new MlCameraUpdate(CameraUpdateFactory.newLatLng(toMl(latLng)));
    }

    @Override
    public ICameraUpdate newCameraUpdateLatLngZoom(LatLng latLng, float zoom) {
        return new MlCameraUpdate(CameraUpdateFactory.newLatLngZoom(toMl(latLng), zoom));
    }

    @Override
    public ICameraUpdate newCameraUpdateLatLngBounds(ILatLngBounds bounds, int padding) {
        return new MlCameraUpdate(CameraUpdateFactory.newLatLngBounds(((MlBounds) bounds).bounds, padding));
    }

    @Override
    public IMapStyleOptions loadRawResourceStyle(Context context, int resId) {
        return MlStyleOptions.INSTANCE;
    }

    @Override
    public String getMapsAppPackageName() {
        return ApplicationLoader.applicationContext.getPackageName();
    }

    @Override
    public int getInstallMapsString() {
        return 0;
    }

    static org.maplibre.android.geometry.LatLng toMl(LatLng latLng) {
        return new org.maplibre.android.geometry.LatLng(latLng.latitude, latLng.longitude);
    }

    static LatLng toApi(org.maplibre.android.geometry.LatLng latLng) {
        return new LatLng(latLng.getLatitude(), latLng.getLongitude());
    }

    static final class MlStyleOptions implements IMapStyleOptions {
        static final MlStyleOptions INSTANCE = new MlStyleOptions();
    }

    static final class MlCameraUpdate implements ICameraUpdate {
        final CameraUpdate update;

        MlCameraUpdate(CameraUpdate update) {
            this.update = update;
        }
    }

    static final class MlBounds implements ILatLngBounds {
        final LatLngBounds bounds;

        MlBounds(LatLngBounds bounds) {
            this.bounds = bounds;
        }

        @Override
        public LatLng getCenter() {
            return toApi(bounds.getCenter());
        }
    }

    static final class MlBoundsBuilder implements ILatLngBoundsBuilder {
        private final ArrayList<org.maplibre.android.geometry.LatLng> points = new ArrayList<>();

        @Override
        public ILatLngBoundsBuilder include(LatLng latLng) {
            points.add(toMl(latLng));
            return this;
        }

        @Override
        public ILatLngBounds build() {
            return new MlBounds(LatLngBounds.Companion.fromLatLngs(points));
        }
    }

    static final class MlMarkerOptions implements IMarkerOptions {
        org.maplibre.android.geometry.LatLng position = new org.maplibre.android.geometry.LatLng(0, 0);
        Bitmap bitmap;
        int iconResId;
        float anchorU = 0.5f, anchorV = 1f;
        boolean flat;

        @Override
        public IMarkerOptions position(LatLng latLng) {
            position = toMl(latLng);
            return this;
        }

        @Override
        public IMarkerOptions icon(Bitmap bitmap) {
            this.bitmap = bitmap;
            iconResId = 0;
            return this;
        }

        @Override
        public IMarkerOptions icon(int resId) {
            iconResId = resId;
            bitmap = null;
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
            return this;
        }

        @Override
        public IMarkerOptions snippet(String snippet) {
            return this;
        }

        @Override
        public IMarkerOptions flat(boolean flat) {
            this.flat = flat;
            return this;
        }
    }

    static final class MlCircleOptions implements ICircleOptions {
        org.maplibre.android.geometry.LatLng center = new org.maplibre.android.geometry.LatLng(0, 0);
        double radiusMeters;
        int stroke = Color.BLACK, fill = Color.TRANSPARENT, strokeWidth;

        @Override
        public ICircleOptions center(LatLng latLng) {
            center = toMl(latLng);
            return this;
        }

        @Override
        public ICircleOptions radius(double radius) {
            radiusMeters = radius;
            return this;
        }

        @Override
        public ICircleOptions strokeColor(int color) {
            stroke = color;
            return this;
        }

        @Override
        public ICircleOptions fillColor(int color) {
            fill = color;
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

    static final class MlMapView extends FrameLayout implements IMapView {
        final MapView mapView;
        final TextView attribution;
        final MapLibreMapsProvider provider;
        MlIMap imap;
        boolean created;
        ITouchInterceptor dispatchInterceptor, interceptInterceptor;
        Runnable layoutListener;

        MlMapView(Context context, MapLibreMapsProvider provider) {
            super(context);
            this.provider = provider;
            MapLibre.getInstance(context);
            MapLibreMapOptions options = MapLibreMapOptions.createFromAttributes(context)
                    .textureMode(true)
                    .attributionEnabled(false)
                    .logoEnabled(false);
            mapView = new MapView(context, options) {
                @Override
                public boolean dispatchTouchEvent(MotionEvent ev) {
                    if (dispatchInterceptor == null) return super.dispatchTouchEvent(ev);
                    return dispatchInterceptor.onInterceptTouchEvent(ev, super::dispatchTouchEvent);
                }

                @Override
                public boolean onInterceptTouchEvent(MotionEvent ev) {
                    if (interceptInterceptor == null) return super.onInterceptTouchEvent(ev);
                    return interceptInterceptor.onInterceptTouchEvent(ev, super::onInterceptTouchEvent);
                }

                @Override
                protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                    super.onLayout(changed, left, top, right, bottom);
                    if (layoutListener != null) layoutListener.run();
                }
            };
            attribution = new TextView(context);
            attribution.setTextSize(10);
            attribution.setTextColor(0xFF000000);
            attribution.setLinkTextColor(Theme.getColor(Theme.key_dialogTextLink));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xCCFFFFFF);
            bg.setCornerRadius(AndroidUtilities.dp(100));
            attribution.setBackground(bg);
            attribution.setPadding(AndroidUtilities.dp(8), AndroidUtilities.dp(3), AndroidUtilities.dp(8), AndroidUtilities.dp(3));
            attribution.setLinksClickable(true);
            attribution.setMovementMethod(LinkMovementMethod.getInstance());
            attribution.setText(Html.fromHtml(ATTRIBUTION_BRIGHT));

            addView(mapView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.START);
            lp.leftMargin = AndroidUtilities.dp(6);
            lp.bottomMargin = AndroidUtilities.dp(6);
            addView(attribution, lp);
        }

        @Override
        public View getView() {
            return this;
        }

        @Override
        public void getMapAsync(Consumer<IMap> callback) {
            if (!created) {
                mapView.onCreate(null);
                mapView.onStart();
                created = true;
            }
            mapView.getMapAsync(mlMap -> {
                mlMap.setMaxZoomPreference(MAX_ZOOM);
                mlMap.setStyle(new Style.Builder().fromUri(BRIGHT_STYLE), style -> {
                    MlIMap map = new MlIMap(this, mlMap, style);
                    imap = map;
                    callback.accept(map);
                });
            });
        }

        @Override
        public void onResume() {
            mapView.onResume();
        }

        @Override
        public void onPause() {
            mapView.onPause();
        }

        @Override
        public void onCreate(Bundle savedInstance) {
            if (!created) {
                mapView.onCreate(savedInstance);
                mapView.onStart();
                created = true;
            }
        }

        @Override
        public void onDestroy() {
            if (imap != null) {
                imap.onDestroy();
                imap = null;
            }
            mapView.onStop();
            mapView.onDestroy();
        }

        @Override
        public void onLowMemory() {
            mapView.onLowMemory();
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
            layoutListener = callback;
        }
    }

    static final class MlIMap implements IMap {
        private final MlMapView viewWrapper;
        private final MapLibreMap mlMap;
        private final ArrayList<MlIMarker> markers = new ArrayList<>();
        private final ArrayList<MlICircle> circles = new ArrayList<>();
        private OnMarkerClickListener markerClickListener;
        private Style currentStyle;
        private boolean destroyed;
        private boolean locationStarted;
        private Consumer<Location> locationConsumer;
        private boolean visualLocationEnabled;
        private MlIMarker myLocationMarker, myHeadingMarker;
        private MlICircle myAccuracyCircle;
        private ILocationServiceProvider.ILocationListener locationListener;
        private boolean refreshScheduled;
        private boolean refreshCirclesScheduled;

        MlIMap(MlMapView viewWrapper, MapLibreMap mlMap, Style initialStyle) {
            this.viewWrapper = viewWrapper;
            this.mlMap = mlMap;
            bindToStyle(initialStyle);
            mlMap.addOnMapClickListener(latLng -> {
                PointF pt = mlMap.getProjection().toScreenLocation(latLng);
                List<Feature> features = mlMap.queryRenderedFeatures(pt, LAYER_MARKERS, LAYER_MARKERS_FLAT);
                if (features.isEmpty()) return false;
                String id = features.get(0).id();
                for (MlIMarker marker : markers) {
                    if (marker.featureId.equals(id)) {
                        return markerClickListener != null && markerClickListener.onClick(marker);
                    }
                }
                return false;
            });
        }

        void onDestroy() {
            destroyed = true;
            if (locationStarted) {
                stopLocation();
            }
            currentStyle = null;
        }

        private void bindToStyle(Style style) {
            currentStyle = style;
            for (MlIMarker marker : markers) {
                if (marker.paddedBitmap != null) {
                    style.addImage(marker.imageId, marker.paddedBitmap);
                }
            }
            style.addSource(new GeoJsonSource(SRC_CIRCLES));
            style.addSource(new GeoJsonSource(SRC_MARKERS));
            style.addSource(new GeoJsonSource(SRC_MARKERS_FLAT));
            style.addLayer(new FillLayer(LAYER_CIRCLES_FILL, SRC_CIRCLES).withProperties(
                    PropertyFactory.fillColor(Expression.toColor(Expression.get("fill")))
            ));
            style.addLayer(new LineLayer(LAYER_CIRCLES_STROKE, SRC_CIRCLES).withProperties(
                    PropertyFactory.lineColor(Expression.toColor(Expression.get("stroke"))),
                    PropertyFactory.lineWidth(Expression.toNumber(Expression.get("strokeWidth")))
            ));
            style.addLayer(markerSymbolLayer(LAYER_MARKERS_FLAT, SRC_MARKERS_FLAT, Property.ICON_ROTATION_ALIGNMENT_MAP));
            style.addLayer(markerSymbolLayer(LAYER_MARKERS, SRC_MARKERS, Property.ICON_ROTATION_ALIGNMENT_VIEWPORT));
            refreshMarkerSources();
            refreshCircleSource();
        }

        private SymbolLayer markerSymbolLayer(String id, String source, String alignment) {
            return new SymbolLayer(id, source).withProperties(
                    PropertyFactory.iconImage(Expression.get("icon")),
                    PropertyFactory.iconRotate(Expression.toNumber(Expression.get("rotation"))),
                    PropertyFactory.iconRotationAlignment(alignment),
                    PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true)
            );
        }

        private void applyToStyle(Runnable action) {
            Style style = currentStyle;
            if (style == null || destroyed || !style.isFullyLoaded()) return;
            try {
                action.run();
            } catch (IllegalStateException ignored) {
            }
        }

        private void refreshMarkers() {
            if (refreshScheduled || destroyed) return;
            refreshScheduled = true;
            viewWrapper.mapView.post(() -> {
                refreshScheduled = false;
                if (!destroyed) refreshMarkerSources();
            });
        }

        private void refreshCircles() {
            if (refreshCirclesScheduled || destroyed) return;
            refreshCirclesScheduled = true;
            viewWrapper.mapView.post(() -> {
                refreshCirclesScheduled = false;
                if (!destroyed) refreshCircleSource();
            });
        }

        private void refreshMarkerSources() {
            applyToStyle(() -> {
                Style style = currentStyle;
                ArrayList<Feature> regular = new ArrayList<>();
                ArrayList<Feature> flat = new ArrayList<>();
                for (MlIMarker marker : markers) {
                    (marker.flat ? flat : regular).add(marker.toFeature());
                }
                GeoJsonSource regularSource = style.getSourceAs(SRC_MARKERS);
                if (regularSource != null) regularSource.setGeoJson(FeatureCollection.fromFeatures(regular));
                GeoJsonSource flatSource = style.getSourceAs(SRC_MARKERS_FLAT);
                if (flatSource != null) flatSource.setGeoJson(FeatureCollection.fromFeatures(flat));
            });
        }

        private void refreshCircleSource() {
            applyToStyle(() -> {
                Style style = currentStyle;
                ArrayList<Feature> features = new ArrayList<>();
                for (MlICircle circle : circles) features.add(circle.toFeature());
                GeoJsonSource source = style.getSourceAs(SRC_CIRCLES);
                if (source != null) source.setGeoJson(FeatureCollection.fromFeatures(features));
            });
        }

        @Override
        public void setMapType(int mapType) {
            Style.Builder builder;
            String attribution;
            if (mapType == MAP_TYPE_SATELLITE || mapType == MAP_TYPE_HYBRID) {
                builder = new Style.Builder().fromJson(SATELLITE_STYLE_JSON);
                attribution = ATTRIBUTION_SATELLITE;
            } else {
                builder = new Style.Builder().fromUri(BRIGHT_STYLE);
                attribution = ATTRIBUTION_BRIGHT;
            }
            viewWrapper.attribution.setText(Html.fromHtml(attribution));
            currentStyle = null;
            mlMap.setStyle(builder, this::bindToStyle);
        }

        @Override
        public void animateCamera(ICameraUpdate update) {
            mlMap.animateCamera(((MlCameraUpdate) update).update);
        }

        @Override
        public void animateCamera(ICameraUpdate update, ICancelableCallback callback) {
            mlMap.animateCamera(((MlCameraUpdate) update).update, callback == null ? null : new MapLibreMap.CancelableCallback() {
                @Override
                public void onFinish() {
                    callback.onFinish();
                }

                @Override
                public void onCancel() {
                    callback.onCancel();
                }
            });
        }

        @Override
        public void animateCamera(ICameraUpdate update, int duration, ICancelableCallback callback) {
            mlMap.animateCamera(((MlCameraUpdate) update).update, duration, callback == null ? null : new MapLibreMap.CancelableCallback() {
                @Override
                public void onFinish() {
                    callback.onFinish();
                }

                @Override
                public void onCancel() {
                    callback.onCancel();
                }
            });
        }

        @Override
        public void moveCamera(ICameraUpdate update) {
            mlMap.moveCamera(((MlCameraUpdate) update).update);
        }

        @Override
        public float getMaxZoomLevel() {
            return MAX_ZOOM;
        }

        @Override
        public float getMinZoomLevel() {
            return (float) mlMap.getMinZoomLevel();
        }

        @Override
        public void setMyLocationEnabled(boolean enabled) {
            visualLocationEnabled = enabled;
            if (enabled) {
                ensureLocationStarted();
                return;
            }
            if (myLocationMarker != null) {
                myLocationMarker.remove();
                myLocationMarker = null;
            }
            if (myHeadingMarker != null) {
                myHeadingMarker.remove();
                myHeadingMarker = null;
            }
            if (myAccuracyCircle != null) {
                myAccuracyCircle.remove();
                myAccuracyCircle = null;
            }
            stopLocationIfIdle();
        }

        @Override
        public IUISettings getUiSettings() {
            return new IUISettings() {
                @Override
                public void setZoomControlsEnabled(boolean enabled) {
                }

                @Override
                public void setMyLocationButtonEnabled(boolean enabled) {
                }

                @Override
                public void setCompassEnabled(boolean enabled) {
                    mlMap.getUiSettings().setCompassEnabled(enabled);
                }
            };
        }

        @Override
        public void setOnCameraIdleListener(Runnable callback) {
            if (callback != null) mlMap.addOnCameraIdleListener(callback::run);
        }

        @Override
        public void setOnCameraMoveStartedListener(OnCameraMoveStartedListener listener) {
            mlMap.addOnCameraMoveStartedListener(reason -> {
                final int out;
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_ANIMATION) {
                    out = OnCameraMoveStartedListener.REASON_API_ANIMATION;
                } else if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_DEVELOPER_ANIMATION) {
                    out = OnCameraMoveStartedListener.REASON_DEVELOPER_ANIMATION;
                } else {
                    out = OnCameraMoveStartedListener.REASON_GESTURE;
                }
                listener.onCameraMoveStarted(out);
            });
        }

        @Override
        public CameraPosition getCameraPosition() {
            org.maplibre.android.camera.CameraPosition position = mlMap.getCameraPosition();
            org.maplibre.android.geometry.LatLng target = position.target;
            if (target == null) target = new org.maplibre.android.geometry.LatLng(0, 0);
            return new CameraPosition(toApi(target), (float) position.zoom);
        }

        @Override
        public void setOnMapLoadedCallback(Runnable callback) {
            if (callback != null) viewWrapper.mapView.addOnDidFinishLoadingMapListener(callback::run);
        }

        @Override
        public IProjection getProjection() {
            return latLng -> {
                PointF pf = mlMap.getProjection().toScreenLocation(toMl(latLng));
                return new Point((int) pf.x, (int) pf.y);
            };
        }

        @Override
        public void setPadding(int left, int top, int right, int bottom) {
            mlMap.setPadding(left, top, right, bottom);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) viewWrapper.attribution.getLayoutParams();
            lp.bottomMargin = bottom + AndroidUtilities.dp(16);
            viewWrapper.attribution.setLayoutParams(lp);
        }

        @Override
        public void setMapStyle(IMapStyleOptions style) {
        }

        @Override
        public IMarker addMarker(IMarkerOptions markerOptions) {
            MlMarkerOptions o = (MlMarkerOptions) markerOptions;
            Bitmap bitmap = o.bitmap;
            if (bitmap == null && o.iconResId != 0) bitmap = resToBitmap(o.iconResId);
            MlIMarker marker = new MlIMarker();
            marker.position = o.position;
            marker.anchorU = o.anchorU;
            marker.anchorV = o.anchorV;
            marker.flat = o.flat;
            marker.updateBitmap(bitmap);
            markers.add(marker);
            refreshMarkers();
            return marker;
        }

        @Override
        public ICircle addCircle(ICircleOptions circleOptions) {
            MlCircleOptions o = (MlCircleOptions) circleOptions;
            MlICircle circle = new MlICircle();
            circle.center = o.center;
            circle.radiusM = o.radiusMeters;
            circle.fill = o.fill;
            circle.stroke = o.stroke;
            circle.strokeWidthPx = o.strokeWidth;
            circles.add(circle);
            refreshCircles();
            return circle;
        }

        @Override
        public void setOnMarkerClickListener(OnMarkerClickListener listener) {
            markerClickListener = listener;
        }

        @Override
        public void setOnCameraMoveListener(Runnable callback) {
            if (callback != null) mlMap.addOnCameraMoveListener(callback::run);
        }

        @Override
        public void setOnMyLocationChangeListener(Consumer<Location> callback) {
            locationConsumer = callback;
            if (callback != null) ensureLocationStarted();
            else stopLocationIfIdle();
        }

        private void ensureLocationStarted() {
            if (locationStarted) return;
            locationStarted = true;
            locationListener = this::onLocation;
            ILocationServiceProvider provider = ApplicationLoader.getLocationServiceProvider();
            ILocationServiceProvider.ILocationRequest request = provider.onCreateLocationRequest();
            provider.requestLocationUpdates(request, locationListener);
            provider.getLastLocation(this::onLocation);
        }

        private void stopLocationIfIdle() {
            if (visualLocationEnabled || locationConsumer != null || !locationStarted) return;
            stopLocation();
        }

        private void stopLocation() {
            if (locationListener != null) {
                ApplicationLoader.getLocationServiceProvider().removeLocationUpdates(locationListener);
                locationListener = null;
            }
            locationStarted = false;
        }

        private void onLocation(Location loc) {
            if (loc == null) return;
            if (locationConsumer != null) locationConsumer.accept(loc);
            if (visualLocationEnabled) updateMyLocationVisuals(loc);
        }

        private void updateMyLocationVisuals(Location loc) {
            LatLng pos = new LatLng(loc.getLatitude(), loc.getLongitude());
            double accuracy = Math.max(1.0, loc.getAccuracy());
            MlMarkerOptions options = new MlMarkerOptions();
            options.position = toMl(pos);
            options.anchorU = 0.5f;
            options.anchorV = 0.5f;
            options.bitmap = blueDotBitmap();
            if (myLocationMarker == null) {
                myLocationMarker = (MlIMarker) addMarker(options);
            } else {
                myLocationMarker.setPosition(pos);
            }
            if (loc.hasBearing()) {
                if (myHeadingMarker == null) {
                    MlMarkerOptions heading = new MlMarkerOptions();
                    heading.position = toMl(pos);
                    heading.anchorU = 0.5f;
                    heading.anchorV = 1f;
                    heading.flat = true;
                    heading.bitmap = headingArrowBitmap(viewWrapper.getContext());
                    myHeadingMarker = (MlIMarker) addMarker(heading);
                } else {
                    myHeadingMarker.setPosition(pos);
                }
                myHeadingMarker.setRotation((int) loc.getBearing());
            } else if (myHeadingMarker != null) {
                myHeadingMarker.remove();
                myHeadingMarker = null;
            }
            if (myAccuracyCircle == null) {
                MlCircleOptions circle = new MlCircleOptions();
                circle.center = toMl(pos);
                circle.radiusMeters = accuracy;
                circle.fill = 0x224285F4;
                circle.stroke = 0x554285F4;
                circle.strokeWidth = AndroidUtilities.dp(1);
                myAccuracyCircle = (MlICircle) addCircle(circle);
            } else {
                myAccuracyCircle.setCenter(pos);
                myAccuracyCircle.setRadius(accuracy);
            }
        }

        private Bitmap resToBitmap(int resId) {
            Drawable drawable = ContextCompat.getDrawable(viewWrapper.getContext(), resId);
            if (drawable == null) return null;
            if (drawable instanceof BitmapDrawable) return ((BitmapDrawable) drawable).getBitmap();
            Bitmap bitmap = Bitmap.createBitmap(Math.max(1, drawable.getIntrinsicWidth()), Math.max(1, drawable.getIntrinsicHeight()), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
            drawable.draw(canvas);
            return bitmap;
        }

        final class MlIMarker implements IMarker {
            final String featureId = "m" + markerIdCounter.incrementAndGet();
            final String imageId = "img_" + featureId;
            org.maplibre.android.geometry.LatLng position = new org.maplibre.android.geometry.LatLng(0, 0);
            float rotation, anchorU = 0.5f, anchorV = 1f;
            boolean flat;
            Bitmap paddedBitmap;
            Object tag;

            void updateBitmap(Bitmap bitmap) {
                if (paddedBitmap != null && currentStyle != null) currentStyle.removeImage(imageId);
                paddedBitmap = bitmap == null ? null : padForCenterAnchor(bitmap, anchorU, anchorV);
                if (paddedBitmap != null && currentStyle != null) currentStyle.addImage(imageId, paddedBitmap);
            }

            Feature toFeature() {
                Feature feature = Feature.fromGeometry(org.maplibre.geojson.Point.fromLngLat(position.getLongitude(), position.getLatitude()), null, featureId);
                feature.addStringProperty("icon", imageId);
                feature.addNumberProperty("rotation", rotation);
                return feature;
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
                return toApi(position);
            }

            @Override
            public void setPosition(LatLng latLng) {
                position = toMl(latLng);
                refreshMarkers();
            }

            @Override
            public void setRotation(float rotation) {
                this.rotation = rotation;
                refreshMarkers();
            }

            @Override
            public void setIcon(Bitmap bitmap) {
                updateBitmap(bitmap);
                refreshMarkers();
            }

            @Override
            public void setIcon(int resId) {
                Bitmap bitmap = resToBitmap(resId);
                if (bitmap != null) {
                    updateBitmap(bitmap);
                    refreshMarkers();
                }
            }

            @Override
            public void remove() {
                if (currentStyle != null) currentStyle.removeImage(imageId);
                markers.remove(this);
                refreshMarkers();
            }
        }

        final class MlICircle implements ICircle {
            final String featureId = "c" + circleIdCounter.incrementAndGet();
            org.maplibre.android.geometry.LatLng center = new org.maplibre.android.geometry.LatLng(0, 0);
            double radiusM;
            int fill = Color.TRANSPARENT, stroke = Color.BLACK;
            float strokeWidthPx;

            Feature toFeature() {
                Polygon polygon = buildCirclePolygon(center, radiusM);
                Feature feature = Feature.fromGeometry(polygon, null, featureId);
                feature.addStringProperty("fill", colorToCss(fill));
                feature.addStringProperty("stroke", colorToCss(stroke));
                feature.addNumberProperty("strokeWidth", strokeWidthPx);
                return feature;
            }

            @Override
            public void setStrokeColor(int color) {
                stroke = color;
                refreshCircles();
            }

            @Override
            public void setFillColor(int color) {
                fill = color;
                refreshCircles();
            }

            @Override
            public void setRadius(double radius) {
                radiusM = radius;
                refreshCircles();
            }

            @Override
            public double getRadius() {
                return radiusM;
            }

            @Override
            public void setCenter(LatLng latLng) {
                center = toMl(latLng);
                refreshCircles();
            }

            @Override
            public void remove() {
                circles.remove(this);
                refreshCircles();
            }
        }
    }

    static Bitmap padForCenterAnchor(Bitmap bitmap, float anchorU, float anchorV) {
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        float cu = anchorU * w, cv = anchorV * h;
        int newW = (int) Math.max(w, 2 * Math.max(cu, w - cu));
        int newH = (int) Math.max(h, 2 * Math.max(cv, h - cv));
        if (newW == w && newH == h) return bitmap;
        Bitmap out = Bitmap.createBitmap(newW, newH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawBitmap(bitmap, newW / 2f - cu, newH / 2f - cv, null);
        return out;
    }

    static Polygon buildCirclePolygon(org.maplibre.android.geometry.LatLng center, double radiusM) {
        int segments = 64;
        ArrayList<org.maplibre.geojson.Point> coords = new ArrayList<>(segments + 1);
        double lat = Math.toRadians(center.getLatitude());
        double lng = Math.toRadians(center.getLongitude());
        double ang = radiusM / 6378137.0;
        for (int i = 0; i <= segments; i++) {
            double brng = 2 * Math.PI * i / segments;
            double lat2 = Math.asin(Math.sin(lat) * Math.cos(ang) + Math.cos(lat) * Math.sin(ang) * Math.cos(brng));
            double lng2 = lng + Math.atan2(Math.sin(brng) * Math.sin(ang) * Math.cos(lat), Math.cos(ang) - Math.sin(lat) * Math.sin(lat2));
            coords.add(org.maplibre.geojson.Point.fromLngLat(Math.toDegrees(lng2), Math.toDegrees(lat2)));
        }
        return Polygon.fromLngLats(java.util.Collections.singletonList(coords));
    }

    static String colorToCss(int c) {
        return "rgba(" + Color.red(c) + "," + Color.green(c) + "," + Color.blue(c) + "," + (Color.alpha(c) / 255f) + ")";
    }

    static Bitmap blueDotBitmap() {
        int sizePx = Math.max(8, AndroidUtilities.dp(18f));
        Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float c = sizePx / 2f;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(c, c, c, paint);
        paint.setColor(0xFF4285F4);
        canvas.drawCircle(c, c, c * 0.78f, paint);
        return bitmap;
    }

    static Bitmap headingArrowBitmap(Context context) {
        float d = context.getResources().getDisplayMetrics().density;
        float triW = AndroidUtilities.dp(10f);
        float triH = triW / 2f;
        float gap = AndroidUtilities.dp(9f);
        int w = (int) triW;
        int h = (int) (triH + gap);
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(w / 2f, 0);
        path.lineTo(w, triH);
        path.lineTo(0, triH);
        path.close();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xFF4285F4);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(0.75f * d);
        paint.setColor(Color.WHITE);
        canvas.drawPath(path, paint);
        return bitmap;
    }
}
