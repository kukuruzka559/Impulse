package com.example.impulse.ui.map;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.location.LocationListenerCompat;
import androidx.core.location.LocationManagerCompat;
import androidx.core.location.LocationRequestCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.example.impulse.EventsApplication;
import com.example.impulse.R;
import com.example.impulse.data.remote.network.NetworkModule;
import com.example.impulse.di.AppContainer;
import com.example.impulse.domain.model.Event;
import com.example.impulse.domain.model.User;
import com.example.impulse.ui.BackgroundTask;
import com.example.impulse.ui.chat.ChatViewModel;
import com.example.impulse.ui.images.ImpulseImageLoaderKt;
import com.example.impulse.ui.news.NewsShareSheet;
import com.example.impulse.ui.profile.ProfileFragment;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.yandex.mapkit.Animation;
import com.yandex.mapkit.geometry.Point;
import com.yandex.mapkit.map.CameraPosition;
import com.yandex.mapkit.map.IconStyle;
import com.yandex.mapkit.map.Map;
import com.yandex.mapkit.map.MapObject;
import com.yandex.mapkit.map.MapObjectCollection;
import com.yandex.mapkit.map.MapObjectTapListener;
import com.yandex.mapkit.map.PlacemarkMapObject;
import com.yandex.mapkit.mapview.MapView;
import com.yandex.runtime.image.ImageProvider;

import java.lang.ref.WeakReference;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executor;

import kotlin.Unit;
import kotlinx.coroutines.flow.FlowKt;
import okhttp3.Cookie;
import okhttp3.HttpUrl;

/**
 * Экран "Карта".
 *
 * Что умеет экран:
 *  1) показывает яндекс-карту с метками мероприятий (название на белой плашке);
 *  2) по нажатию на метку открывает нижнюю карточку мероприятия;
 *  3) в карточке можно добавить мероприятие в календарь, открыть его на карте, поделиться в чат,
 *     перейти в профиль автора;
 *  4) вверху экрана (в MainActivity) есть строка поиска (лупа) и кнопка фильтров;
 *     поиск и фильтры приходят сюда через методы onSearchQueryChanged() и showFilters();
 *  5) показывает синюю точку пользователя по геолокации (с аватаром пользователя).
 *
 * Весь код экрана находится в этом одном файле, чтобы его было проще объяснять.
 */
public class MapFragment extends Fragment {

    /** Ключ, через который другие экраны просят показать конкретное мероприятие на карте. */
    public static final String ARG_EVENT_ID = "eventId";

    private static final String TAG = "MapFragment";
    private static final String STATE_SEARCH_QUERY = "mapSearchQuery";
    private static final String STATE_CITY_QUERY = "mapCityQuery";
    private static final String STATE_SHOW_PAST_EVENTS = "mapShowPastEvents";
    private static final double DEFAULT_LATITUDE = 53.9006;   // Минск по умолчанию
    private static final double DEFAULT_LONGITUDE = 27.5590;
    private static final float DEFAULT_ZOOM = 12.0f;
    private static final float USER_LOCATION_ZOOM = 16.0f;
    private static final float USER_MARKER_Z_INDEX = 100f;
    private static final float USER_MARKER_SIZE_DP = 48f;
    private static final long LOCATION_UPDATE_INTERVAL_MS = 5000L;
    private static final long LOCATION_MIN_UPDATE_INTERVAL_MS = 2000L;
    private static final float LOCATION_MIN_UPDATE_DISTANCE_METERS = 5f;

    // --- Ссылки на экран и карту ---
    private View rootView;                    // корневая разметка fragment_map.xml
    private MapView mapView;                  // виджет Яндекс.Карты
    private ChatViewModel chatViewModel;      // нужен для отправки мероприятия в чат
    private final List<MapObjectTapListener> tapListeners = new ArrayList<>(); // слушатели нажатий на метки (храним, чтобы не удалил сборщик мусора)

    // --- Данные экрана ---
    private List<Event> currentEvents = new ArrayList<>(); // все мероприятия, которые сейчас известны экрану
    private String searchQuery = "";          // текст из строки поиска (лупы) сверху
    private String cityQuery = "";            // город из окна фильтров
    private boolean showPastEvents = false;   // показывать ли уже прошедшие мероприятия
    private final Set<Long> calendarEventIds = new HashSet<>(); // id мероприятий, которые уже в календаре пользователя
    private final Set<Long> joiningEventIds = new HashSet<>();  // id мероприятий, на которые сейчас идёт запрос "добавить в календарь"

    // --- Карточка мероприятия внизу экрана ---
    private View selectedEventCard;           // разметка открытой карточки (item_event)
    private Event selectedCardEvent;          // мероприятие, которое показано в открытой карточке
    private BottomSheetDialog eventCardDialog; // сам нижний диалог карточки
    private Long focusedEventId;              // id мероприятия, на которое уже переехали камерой (чтобы не делать это дважды)

    // --- Объекты на карте ---
    private MapObjectCollection eventObjects; // слой с метками мероприятий (его можно очищать и перерисовывать)
    private MapObjectCollection userObjects;  // отдельный слой с точкой пользователя (не очищается при поиске)
    private PlacemarkMapObject userPlacemark; // метка пользователя (синий круг с аватаром)
    private Point lastUserPoint;              // последняя известная точка пользователя
    private long lastLocationTime = 0L;       // время последнего принятого обновления геолокации
    private boolean cameraCenteredOnUser = false; // один раз при старте автоматически центрируем карту на пользователе
    private boolean locationUpdatesStarted = false; // чтобы не запускать слежение за геолокацией дважды
    private final List<CancellationSignal> locationCancellations = new ArrayList<>(); // отмены одиночных запросов текущей геопозиции

    // --- Иконка пользователя (круг с аватаром) ---
    private String currentAvatarUrl;          // URL аватара, который сейчас загружен
    private ImageProvider userIconProvider;   // готовая иконка с аватаром для метки пользователя
    private ImageProvider defaultIconProvider;// запасная иконка (синий круг с силуэтом), если аватара нет
    private CustomTarget<Bitmap> avatarLoadTarget; // задача загрузки аватара через Glide

    /**
     * Слушатель геолокации: Android сам вызывает этот метод, когда узнаёт новые координаты.
     */
    private final LocationListenerCompat locationListener = new LocationListenerCompat() {
        @Override
        public void onLocationChanged(@NonNull Location location) {
            // Передаём новые координаты в общий обработчик.
            handleLocationUpdate(location);
        }
    };

    /**
     * Запрос разрешения на геолокацию.
     * Когда пользователь нажмёт "Разрешить" или "Запретить", сработает этот колбэк.
     */
    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), permissions -> {
                // Проверяем, выдано ли хотя бы одно из разрешений (точное или приблизительное).
                boolean granted = false;
                for (Boolean value : permissions.values()) {
                    if (Boolean.TRUE.equals(value)) {
                        granted = true;
                        break;
                    }
                }
                if (granted || hasLocationPermission()) {
                    // Разрешение есть — запускаем показ точки пользователя.
                    startUserLocation();
                } else if (getContext() != null) {
                    // Разрешения нет — честно сообщаем пользователю, что точка не появится.
                    Toast.makeText(getContext(),
                            "Без доступа к геолокации не получится показать ваше местоположение",
                            Toast.LENGTH_SHORT).show();
                }
            });

    /** Создаём разметку экрана карты. */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        rootView = inflater.inflate(R.layout.fragment_map, container, false); // надуваем fragment_map.xml
        mapView = rootView.findViewById(R.id.mapView);                        // находим Яндекс.Карту по id
        return rootView;                                                      // возвращаем экран системе
    }

    /** Экран создан: восстанавливаем состояние и настраиваем карту/геолокацию. */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Восстанавливаем текст поиска, город и галочку "прошедшие" после поворота экрана.
        if (savedInstanceState != null) {
            searchQuery = savedInstanceState.getString(STATE_SEARCH_QUERY, "");
            cityQuery = savedInstanceState.getString(STATE_CITY_QUERY, "");
            showPastEvents = savedInstanceState.getBoolean(STATE_SHOW_PAST_EVENTS, false);
        }

        // ChatViewModel нужен только для кнопки "Поделиться" в карточке мероприятия.
        chatViewModel = new ViewModelProvider(this).get(ChatViewModel.class);

        setupMap();                 // задаём начальную позицию камеры и создаём слои карты
        checkLocationPermission();  // спрашиваем разрешение и включаем геолокацию
        if (lastUserPoint != null) {
            // Если точка уже была получена раньше — сразу рисуем её на карте.
            updateUserMarker(lastUserPoint);
        }
        // Сразу показываем кнопку фильтра в правильном цвете.
        updateFilterButton();
    }

    /** Каждый раз при возвращении на экран обновляем данные с сервера. */
    @Override
    public void onResume() {
        super.onResume();
        // Берём текущего пользователя из репозитория авторизации и обновляем его аватар на карте.
        User user = getCurrentUser();
        updateAvatar(user == null ? null : user.getAvatarUrl());
        // Загружаем календарь и мероприятия с сервера.
        refreshAll();
    }

    // ============================================================================================
    //  ПОИСК И ФИЛЬТРЫ (эти методы вызывает MainActivity, где находится строка поиска и кнопка фильтра)
    // ============================================================================================

    /**
     * Вызывается из MainActivity, когда пользователь печатает/стирает текст в строке поиска (лупа).
     * Здесь мы просто запоминаем новый текст и заново расставляем метки на карте.
     */
    public void onSearchQueryChanged(String query) {
        // Если текст не изменился — ничего не перерисовываем.
        if (Objects.equals(searchQuery, query)) return;
        searchQuery = query == null ? "" : query; // запоминаем новый поисковый запрос
        showEventMarkers();                       // фильтруем мероприятия и заново рисуем метки
    }

    /** Возвращает текущий текст поиска (MainActivity подставляет его в строку поиска). */
    public String getCurrentSearchQuery() {
        return searchQuery;
    }

    /** True, если включён хотя бы один фильтр (город или показ прошедших) — от этого зависит цвет кнопки фильтра. */
    public boolean isFilterActive() {
        return !cityQuery.trim().isEmpty() || showPastEvents;
    }

    /**
     * Вызывается из MainActivity при нажатии на кнопку фильтра (иконка воронки/фильтра).
     * Открывает окно "Фильтры" с полем города и галочкой "Показывать прошедшие мероприятия".
     */
    public void showFilters() {
        Context context = requireContext();

        // Собираем содержимое окна вручную: заголовок + подзаголовок + поле города + галочка.
        LinearLayout content = dialogContent("Фильтры", "Укажи город и выбери дополнительные параметры");

        // Надпись "Искать в городе".
        TextView cityLabel = new TextView(context);
        cityLabel.setText("Искать в городе");
        cityLabel.setTextColor(Color.parseColor("#464B52"));
        cityLabel.setTextSize(14f);
        content.addView(cityLabel);

        // Поле ввода города.
        TextInputEditText cityInput = new TextInputEditText(context);
        cityInput.setSingleLine(true);
        cityInput.setText(cityQuery); // подставляем ранее введённый город
        cityInput.setTextColor(Color.parseColor("#464B52"));
        cityInput.setTextSize(16f);
        cityInput.setPadding(dp(16), 0, dp(16), 0);
        cityInput.setBackground(null);

        // Красивая голубая подложка вокруг поля (TextInputLayout).
        TextInputLayout cityLayout = new TextInputLayout(context);
        cityLayout.setHint(null);
        cityLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_FILLED);
        cityLayout.setBoxBackgroundColor(Color.parseColor("#F3F8FF"));
        cityLayout.setBoxCornerRadii(dp(12), dp(12), dp(12), dp(12));
        cityLayout.setBoxStrokeWidth(0);
        cityLayout.setBoxStrokeWidthFocused(0);
        cityLayout.addView(cityInput, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));

        // Добавляем поле с небольшим отступом сверху.
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        layoutParams.topMargin = dp(6);
        content.addView(cityLayout, layoutParams);

        // Галочка "Показывать прошедшие мероприятия".
        CheckBox checkBox = new CheckBox(context);
        checkBox.setText("Показывать прошедшие мероприятия");
        checkBox.setChecked(showPastEvents);
        checkBox.setPadding(0, dp(12), 0, dp(12));
        content.addView(checkBox);

        // Показываем диалог с кнопками "Отмена" и "Применить".
        AlertDialog dialog = new MaterialAlertDialogBuilder(context, R.style.ThemeOverlay_Impulse_NewsDialog)
                .setView(content)
                .setBackground(ContextCompat.getDrawable(context, R.drawable.bg_news_sort_dialog))
                .setNegativeButton("Отмена", null) // "Отмена" просто закрывает окно без изменений
                .setPositiveButton("Применить", (d, which) -> {
                    // Нажали "Применить": сохраняем город (без пробелов по краям) и состояние галочки.
                    cityQuery = cityInput.getText() == null ? "" : cityInput.getText().toString().trim();
                    showPastEvents = checkBox.isChecked();
                    showEventMarkers();   // перерисовываем метки с учётом новых фильтров
                    updateFilterButton(); // перекрашиваем кнопку фильтра (синяя, если фильтр активен)
                })
                .show();

        // Красим текст кнопок диалога.
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Color.parseColor("#707A85"));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Color.parseColor("#4792FF"));
    }

    /** Создаёт вертикальную колонку с заголовком и подзаголовком для окна фильтров. */
    private LinearLayout dialogContent(String title, String subtitle) {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(22), dp(22), dp(22), dp(8));

        TextView titleView = new TextView(requireContext());
        titleView.setText(title);
        titleView.setTextColor(Color.parseColor("#464B52"));
        titleView.setTextSize(20f);
        titleView.setTypeface(titleView.getTypeface(), Typeface.BOLD);
        layout.addView(titleView);

        TextView subtitleView = new TextView(requireContext());
        subtitleView.setText(subtitle);
        subtitleView.setTextColor(Color.parseColor("#707A85"));
        subtitleView.setTextSize(14f);
        subtitleView.setPadding(0, dp(5), 0, 0);
        layout.addView(subtitleView);

        return layout;
    }

    /** Переводит dp (независимые пиксели) в реальные пиксели экрана. */
    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    /** Перекрашивает кнопку фильтра в шапке: синяя — фильтр включён, серая — выключен. */
    private void updateFilterButton() {
        if (getActivity() == null) return;
        ImageButton filterButton = getActivity().findViewById(R.id.mapFilterButton);
        if (filterButton == null) return;
        String color = isFilterActive() ? "#4792FF" : "#C0C5CC";
        filterButton.setImageTintList(ColorStateList.valueOf(Color.parseColor(color)));
    }

    // ============================================================================================
    //  КАРТА И МЕТКИ
    // ============================================================================================

    /** Настраиваем карту: начальная камера на Минске и два слоя объектов. */
    private void setupMap() {
        Map map = mapView.getMap(); // получаем саму карту из виджета
        // Перемещаем камеру на центр Минска с зумом 12.
        map.move(new CameraPosition(new Point(DEFAULT_LATITUDE, DEFAULT_LONGITUDE), DEFAULT_ZOOM, 0f, 0f));
        // Слой для меток мероприятий: при поиске/обновлении его можно полностью очистить.
        eventObjects = map.getMapObjects().addCollection();
        // Отдельный слой для точки пользователя, чтобы очистка меток его не удаляла.
        userObjects = map.getMapObjects().addCollection();
    }

    /**
     * Если экран открыли с параметром eventId (например, из чата или профиля),
     * переезжаем к этому мероприятию и открываем его карточку.
     */
    private void focusRequestedEvent() {
        // Читаем eventId из аргументов экрана; если его нет — выходим.
        long eventId = getArguments() == null ? -1L : getArguments().getLong(ARG_EVENT_ID, -1L);
        if (eventId <= 0L) return;
        // Если на это мероприятие уже наводились — второй раз не наводим.
        if (focusedEventId != null && focusedEventId == eventId) return;

        // Ищем мероприятие среди загруженных.
        Event event = findEventById(eventId);
        if (event == null) return; // данные ещё не пришли — попробуем в следующий раз

        Double latitude = event.getLatitude();
        Double longitude = event.getLongitude();
        if (latitude == null || longitude == null) {
            // У мероприятия нет координат — показываем сообщение и запоминаем, что уже пытались.
            Toast.makeText(requireContext(), R.string.event_no_coordinates, Toast.LENGTH_SHORT).show();
            focusedEventId = eventId;
            return;
        }

        // Запоминаем, что уже навели камеру, и переезжаем к мероприятию.
        focusedEventId = eventId;
        mapView.getMap().move(new CameraPosition(new Point(latitude, longitude), 16f, 0f, 0f));
        showEventCard(event); // открываем нижнюю карточку мероприятия
    }

    /** Ищет мероприятие по id в текущем списке. */
    private Event findEventById(long id) {
        for (Event event : currentEvents) {
            if (event.getId() == id) return event;
        }
        return null;
    }

    /**
     * Перерисовывает все метки мероприятий с учётом поиска (searchQuery),
     * фильтра по городу (cityQuery) и галочки "прошедшие" (showPastEvents).
     */
    private void showEventMarkers() {
        if (eventObjects == null || getContext() == null) return;

        // Сначала убираем старые метки и старых слушателей нажатий.
        eventObjects.clear();
        tapListeners.clear();

        String query = searchQuery.trim(); // текст из лупы без пробелов по краям
        String city = cityQuery.trim();    // город из фильтра
        long now = System.currentTimeMillis(); // текущее время, чтобы отличать прошедшие мероприятия

        for (Event event : currentEvents) {
            Double latitude = event.getLatitude();
            Double longitude = event.getLongitude();
            // 1) Мероприятие без координат на карту не ставим.
            if (latitude == null || longitude == null) continue;
            // 2) Если в поиске что-то написано, название должно содержать этот текст (без учёта регистра).
            if (!query.isEmpty() && !containsIgnoreCase(event.getTitle(), query)) continue;
            // 3) Если выбран город, адрес мероприятия должен содержать название города.
            if (!city.isEmpty() && !containsIgnoreCase(event.getLocation(), city)) continue;
            // 4) Прошедшие мероприятия скрываем, если не стоит галочка "показывать прошедшие".
            if (!showPastEvents && event.getStartAtMillis() < now) continue;

            // Создаём метку на карте в нужной точке.
            PlacemarkMapObject placemark = eventObjects.addPlacemark();
            placemark.setGeometry(new Point(latitude, longitude));
            // Рисуем белую плашку с названием и ставим её иконкой метки.
            placemark.setIcon(ImageProvider.fromBitmap(buildEventMarkerBitmap(event.getTitle())), eventIconStyle());

            // Нажатие на метку открывает карточку именно этого мероприятия.
            MapObjectTapListener listener = new MapObjectTapListener() {
                @Override
                public boolean onMapObjectTap(@NonNull MapObject mapObject, @NonNull Point point) {
                    showEventCard(event);
                    return true; // true = нажатие обработано
                }
            };
            tapListeners.add(listener); // держим ссылку, чтобы слушатель не пропал
            placemark.addTapListener(new WeakReference<>(listener)); // привязываем слушатель к метке
        }
    }

    /** Проверяет, содержит ли строка текст без учёта регистра. */
    private boolean containsIgnoreCase(String text, String part) {
        if (text == null) return false;
        return text.toLowerCase(Locale.ROOT).contains(part.toLowerCase(Locale.ROOT));
    }

    /** Настройки иконки метки мероприятия: якорь по центру. */
    private IconStyle eventIconStyle() {
        return new IconStyle().setAnchor(new PointF(0.5f, 0.5f));
    }

    /**
     * Рисует картинку метки мероприятия: белая закруглённая плашка,
     * синяя точка слева и название мероприятия (длинное обрезается многоточием).
     */
    private Bitmap buildEventMarkerBitmap(String title) {
        float density = getResources().getDisplayMetrics().density;
        float maxTextWidth = 168f * density;

        // Настройки шрифта названия.
        TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.parseColor("#30343B"));
        textPaint.setTextSize(13f * density);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

        // Если название слишком длинное — обрезаем и добавляем "...".
        String visibleTitle = TextUtils.ellipsize(title, textPaint, maxTextWidth, TextUtils.TruncateAt.END).toString();
        float textWidth = textPaint.measureText(visibleTitle);

        float horizontalPadding = 12f * density;
        float dotRadius = 4f * density;
        float dotGap = 8f * density;
        int width = (int) Math.max(horizontalPadding * 2 + dotRadius * 2 + dotGap + textWidth, 48f * density);
        int height = (int) (38f * density);

        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        float top = 2f * density;
        float bottom = height - 3f * density;
        // Белая подложка с лёгкой тенью.
        Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        backgroundPaint.setColor(Color.WHITE);
        backgroundPaint.setShadowLayer(3f * density, 0f, 1.5f * density, 0x33000000);
        canvas.drawRoundRect(new RectF(2f * density, top, width - 2f * density, bottom),
                12f * density, 12f * density, backgroundPaint);

        // Синяя точка слева от текста.
        Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotPaint.setColor(ContextCompat.getColor(requireContext(), R.color.color_accent_blue));
        canvas.drawCircle(horizontalPadding + 2f * density, (top + bottom) / 2f, dotRadius, dotPaint);

        // Текст названия по центру плашки.
        Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
        float textY = (top + bottom - fontMetrics.ascent - fontMetrics.descent) / 2f;
        canvas.drawText(visibleTitle, horizontalPadding + dotRadius * 2 + dotGap, textY, textPaint);
        return bitmap;
    }

    // ============================================================================================
    //  КАРТОЧКА МЕРОПРИЯТИЯ (открывается при нажатии на метку)
    // ============================================================================================

    /** Показывает нижнюю карточку мероприятия (item_event внутри view_map_event_card). */
    private void showEventCard(Event event) {
        // Если была открыта другая карточка — закрываем её.
        if (eventCardDialog != null) eventCardDialog.dismiss();

        Context context = requireContext();
        LayoutInflater inflater = LayoutInflater.from(context);

        // Надуваем оболочку карточки и контейнер внутри неё.
        FrameLayout card = (FrameLayout) inflater.inflate(R.layout.view_map_event_card, new FrameLayout(context), false);
        LinearLayout container = card.findViewById(R.id.eventCardContainer);

        // Внутрь контейнера кладём стандартную разметку мероприятия item_event.
        View eventView = inflater.inflate(R.layout.item_event, container, false);
        container.addView(eventView);
        selectedEventCard = eventView;   // запоминаем карточку, чтобы обновлять кнопку календаря
        selectedCardEvent = event;       // запоминаем мероприятие этой карточки

        // Кнопка редактирования на карте не нужна — прячем её.
        eventView.findViewById(R.id.btnEditEvent).setVisibility(View.GONE);

        // Заполняем тексты карточки данными мероприятия.
        ((TextView) eventView.findViewById(R.id.tvEventTitle)).setText(event.getTitle());
        ((TextView) eventView.findViewById(R.id.tvEventDescription)).setText(event.getDescription());
        ((TextView) eventView.findViewById(R.id.tvEventDate)).setText(
                new SimpleDateFormat("d MMMM", new Locale("ru")).format(new Date(event.getStartAtMillis())));
        ((TextView) eventView.findViewById(R.id.tvEventTime)).setText(
                new SimpleDateFormat("H:mm", Locale.getDefault()).format(new Date(event.getStartAtMillis())));
        ((TextView) eventView.findViewById(R.id.tvAuthorName)).setText(event.getAuthorName());

        // Аватар автора (круглый).
        ImageView authorAvatar = eventView.findViewById(R.id.ivAuthorAvatar);
        ImpulseImageLoaderKt.loadImpulseImage(authorAvatar, event.getAuthorAvatarUrl(), R.drawable.ic_avatar_placeholder, true);

        // Нажатие на аватар или имя автора открывает профиль автора.
        View.OnClickListener openAuthor = v -> {
            if (event.getAuthorId() > 0L) {
                Bundle args = new Bundle();
                args.putLong(ProfileFragment.ARG_PROFILE_USER_ID, event.getAuthorId());
                NavHostFragment.findNavController(this).navigate(R.id.profileFragment, args);
            }
        };
        authorAvatar.setOnClickListener(openAuthor);
        eventView.findViewById(R.id.tvAuthorName).setOnClickListener(openAuthor);

        // Адрес, число участников, картинка мероприятия.
        ((TextView) eventView.findViewById(R.id.tvEventAddress)).setText(event.getLocation());
        ((TextView) eventView.findViewById(R.id.tvParticipants)).setText(event.getParticipantsCount() + " участников");
        ImageView eventImage = eventView.findViewById(R.id.ivEventImage);
        ImpulseImageLoaderKt.loadImpulseImage(eventImage, event.getImageUrl(), R.drawable.event_placeholder, false);

        // Кнопка "Добавить в календарь" / "В календаре".
        MaterialButton addToCalendarButton = eventView.findViewById(R.id.btnAddToCalendar);
        bindAddToCalendarButton(addToCalendarButton, event);
        addToCalendarButton.setOnClickListener(v -> addEventToCalendar(event));

        // Кнопка "Показать на карте" (переезд камеры к мероприятию).
        eventView.findViewById(R.id.btnEventLocation).setOnClickListener(v -> showEventOnMap(event));

        // Кнопка "Поделиться" — открывает тот же лист выбора чата, что и в новостях.
        eventView.findViewById(R.id.btnShareEvent).setOnClickListener(v ->
                new NewsShareSheet(this, chatViewModel, rootView).show(event));

        // Создаём нижний диалог (BottomSheetDialog) и кладём в него карточку.
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        eventCardDialog = dialog;
        dialog.setContentView(card);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            dialog.getWindow().setGravity(Gravity.BOTTOM);
        }
        // Диалог сразу развёрнут, не сворачивается и его можно тянуть вниз для закрытия.
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.getBehavior().setDraggable(true);
        // Когда карточку закрыли — забываем про неё.
        dialog.setOnDismissListener(d -> {
            selectedEventCard = null;
            selectedCardEvent = null;
            if (eventCardDialog == dialog) eventCardDialog = null;
        });
        dialog.show();
    }

    /** Собирает все id мероприятий, которые сейчас находятся в календаре пользователя. */
    private Set<Long> calendarEventIdsWithAuthored() {
        long userId = getCurrentUserId();
        Set<Long> ids = new HashSet<>(calendarEventIds); // то, что пришло с сервера как "я участвую"
        for (Event event : currentEvents) {
            // Свои мероприятия автор всегда видит в календаре.
            if (event.getAuthorId() == userId) ids.add(event.getId());
        }
        return ids;
    }

    /** Если карточка открыта — обновляет на ней кнопку "Добавить в календарь". */
    private void updateSelectedEventCalendarButton() {
        if (selectedCardEvent == null || selectedEventCard == null) return;
        MaterialButton button = selectedEventCard.findViewById(R.id.btnAddToCalendar);
        if (button != null) bindAddToCalendarButton(button, selectedCardEvent);
    }

    /** Приводит кнопку календаря в нужный вид: "В календаре" (серая) или "Добавить" (синяя). */
    private void bindAddToCalendarButton(MaterialButton button, Event event) {
        Context context = button.getContext();
        boolean inCalendar = calendarEventIdsWithAuthored().contains(event.getId());
        // Кнопку нельзя нажимать, если уже добавлено или запрос уже идёт.
        button.setEnabled(!inCalendar && !joiningEventIds.contains(event.getId()));
        if (inCalendar) {
            button.setText(context.getString(R.string.event_in_calendar));
            button.setContentDescription(context.getString(R.string.event_in_calendar));
            button.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.color_secondary_button_background)));
            button.setTextColor(ContextCompat.getColor(context, R.color.color_dark_gray));
            button.setIconTint(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.color_dark_gray)));
        } else {
            button.setText(context.getString(R.string.event_add_to_calendar));
            button.setContentDescription(context.getString(R.string.event_add_to_calendar));
            button.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.color_accent_blue)));
            button.setTextColor(ContextCompat.getColor(context, R.color.color_white));
            button.setIconTint(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.color_white)));
        }
    }

    /**
     * Нажатие на кнопку "Добавить в календарь" в карточке:
     * отправляет запрос на сервер, показывает сообщение и обновляет карту.
     */
    private void addEventToCalendar(Event event) {
        long id = event.getId();
        // Если уже в календаре или запрос уже отправлен — ничего не делаем.
        if (calendarEventIdsWithAuthored().contains(id) || joiningEventIds.contains(id)) return;
        // Своё мероприятие нельзя "присоединить" — оно и так в календаре.
        if (event.getAuthorId() == getCurrentUserId()) {
            Toast.makeText(requireContext(), R.string.event_own_join_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }

        // Помечаем, что запрос идёт (кнопка сразу становится неактивной).
        joiningEventIds.add(id);
        updateSelectedEventCalendarButton();

        // Отправляем запрос "присоединиться к мероприятию" в фон.
        BackgroundTask.<Unit>run(
                continuation -> getEventRepository().join(id, continuation),
                (result, error) -> {
                    // Успех — добавляем id в список календаря.
                    if (error == null) calendarEventIds.add(id);
                    // В любом случае запрос закончился — снимаем пометку "идёт запрос".
                    joiningEventIds.remove(id);
                    if (!isAdded()) return;
                    // Обновляем кнопку (при ошибке снова станет активной).
                    updateSelectedEventCalendarButton();

                    // Показываем сообщение: текст ошибки или стандартный текст.
                    String message;
                    if (error == null) {
                        message = getString(R.string.event_joined);
                    } else if (error.getMessage() != null && !error.getMessage().trim().isEmpty()) {
                        message = error.getMessage();
                    } else {
                        message = getString(R.string.event_join_failed);
                    }
                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();

                    // Если добавили успешно — обновляем данные с сервера.
                    if (error == null) refreshAll();
                });
    }

    /** Кнопка "Показать на карте" в карточке: переезжаем камерой к мероприятию и закрываем карточку. */
    private void showEventOnMap(Event event) {
        Double latitude = event.getLatitude();
        Double longitude = event.getLongitude();
        if (latitude == null || longitude == null) {
            Toast.makeText(requireContext(), R.string.event_no_coordinates, Toast.LENGTH_SHORT).show();
            return;
        }
        focusedEventId = event.getId();
        mapView.getMap().move(new CameraPosition(new Point(latitude, longitude), 16f, 0f, 0f));
        if (eventCardDialog != null) eventCardDialog.dismiss();
    }

    // ============================================================================================
    //  ЗАГРУЗКА ДАННЫХ (репозиторий в фоне)
    // ============================================================================================

    /** Загружает список календаря и все мероприятия с сервера. */
    private void refreshAll() {
        final long userId = getCurrentUserId();
        if (userId > 0L) {
            // Сначала узнаём, какие мероприятия уже в календаре пользователя.
            BackgroundTask.<Set<Long>>run(
                    continuation -> getEventRepository().refreshJoined(userId, continuation),
                    (result, error) -> {
                        // Если всё хорошо — сохраняем id для кнопки "В календаре".
                        if (error == null && result != null && isAdded()) {
                            calendarEventIds.clear();
                            calendarEventIds.addAll(result);
                            updateSelectedEventCalendarButton();
                        }
                        // Ошибку календаря игнорируем (как и раньше), затем грузим мероприятия.
                        refreshEventsFromServer();
                    });
        } else {
            // Пользователь не определён — просто грузим мероприятия.
            refreshEventsFromServer();
        }
    }

    /** Обновляет мероприятия из сети, затем берёт актуальный список из локальной базы. */
    private void refreshEventsFromServer() {
        BackgroundTask.<Unit>run(
                continuation -> getEventRepository().refreshEvents(continuation),
                (result, error) -> {
                    // Если сервер недоступен — запомним текст ошибки, но всё равно покажем кэш.
                    String errorMessage = error == null ? null : userMessage(error);
                    loadCachedEvents(errorMessage);
                });
    }

    /** Читает мероприятия из локальной базы (кэша) и перерисовывает карту. */
    private void loadCachedEvents(final String errorMessage) {
        BackgroundTask.<List<Event>>run(
                continuation -> FlowKt.first(getEventRepository().observeEvents(), continuation),
                (result, error) -> {
                    if (!isAdded() || rootView == null) return;
                    // Если чтение удалось — обновляем список мероприятий.
                    if (error == null && result != null) {
                        currentEvents = new ArrayList<>(result);
                    }
                    // Если при обновлении с сервера была ошибка — показываем её пользователю.
                    if (errorMessage != null) {
                        Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show();
                    }
                    showEventMarkers();                 // рисуем метки
                    focusRequestedEvent();              // если нужно — наводимся на выбранное мероприятие
                    updateSelectedEventCalendarButton(); // обновляем кнопку в открытой карточке
                });
    }

    /** Достаёт человекочитаемый текст ошибки (или общий текст, если сообщение пустое). */
    private String userMessage(Throwable error) {
        if (error != null && error.getMessage() != null && !error.getMessage().trim().isEmpty()) {
            return error.getMessage();
        }
        return "Не удалось выполнить запрос.";
    }

    // ============================================================================================
    //  ГЕОЛОКАЦИЯ ПОЛЬЗОВАТЕЛЯ
    // ============================================================================================

    /** Если разрешение уже есть — включаем геолокацию, иначе просим разрешение у пользователя. */
    private void checkLocationPermission() {
        if (hasLocationPermission()) {
            startUserLocation();
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    /** Проверяет, выдано ли приложению хотя бы одно разрешение на местоположение. */
    private boolean hasLocationPermission() {
        Context context = getContext();
        if (context == null) return false;
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /** Запускает слежение за геолокацией и сразу показывает последнюю известную точку. */
    @SuppressLint("MissingPermission")
    private void startUserLocation() {
        // Защита от повторного запуска, отсутствующей разметки и отсутствующего разрешения.
        if (locationUpdatesStarted || rootView == null || !hasLocationPermission()) return;
        Context context = getContext();
        if (context == null) return;
        LocationManager manager = (LocationManager) context.getApplicationContext().getSystemService(Context.LOCATION_SERVICE);
        if (manager == null) return;

        // Если геолокация выключена в настройках телефона — сообщаем об этом.
        if (!LocationManagerCompat.isLocationEnabled(manager)) {
            Toast.makeText(context, "Включите геолокацию, чтобы показать ваше местоположение на карте", Toast.LENGTH_SHORT).show();
            return;
        }

        // Собираем доступные источники координат (GPS и сеть).
        List<String> providers = new ArrayList<>();
        if (LocationManagerCompat.hasProvider(manager, LocationManager.GPS_PROVIDER)) {
            providers.add(LocationManager.GPS_PROVIDER);
        }
        if (LocationManagerCompat.hasProvider(manager, LocationManager.NETWORK_PROVIDER)) {
            providers.add(LocationManager.NETWORK_PROVIDER);
        }
        if (providers.isEmpty()) return;

        locationUpdatesStarted = true;

        // Сначала пробуем показать последнюю известную позицию (самую свежую из источников).
        Location newest = null;
        for (String provider : providers) {
            try {
                Location location = manager.getLastKnownLocation(provider);
                if (location != null && (newest == null || location.getTime() > newest.getTime())) {
                    newest = location;
                }
            } catch (Exception ignored) {
                // Нет доступа к этому источнику — пропускаем.
            }
        }
        if (newest != null) handleLocationUpdate(newest);

        // Настраиваем частоту обновлений: раз в 5 секунд, не чаще 2 секунд и не ближе 5 метров.
        LocationRequestCompat request = new LocationRequestCompat.Builder(LOCATION_UPDATE_INTERVAL_MS)
                .setMinUpdateIntervalMillis(LOCATION_MIN_UPDATE_INTERVAL_MS)
                .setMinUpdateDistanceMeters(LOCATION_MIN_UPDATE_DISTANCE_METERS)
                .setQuality(LocationRequestCompat.QUALITY_BALANCED_POWER_ACCURACY)
                .build();
        Executor executor = ContextCompat.getMainExecutor(context);

        // Подписываемся на обновления и отдельно запрашиваем текущую позицию по каждому источнику.
        for (String provider : providers) {
            try {
                LocationManagerCompat.requestLocationUpdates(manager, provider, request, executor, locationListener);
            } catch (Exception ignored) {
                // Источник недоступен — пропускаем.
            }
            CancellationSignal signal = new CancellationSignal();
            locationCancellations.add(signal);
            try {
                LocationManagerCompat.getCurrentLocation(manager, provider, signal, executor, location -> {
                    if (location != null) handleLocationUpdate(location);
                });
            } catch (Exception ignored) {
                // Источник недоступен — пропускаем.
            }
        }
    }

    /** Останавливает слежение за геолокацией и отменяет одиночные запросы координат. */
    private void stopUserLocation() {
        // Отменяем все запросы "получить текущую позицию".
        for (CancellationSignal signal : locationCancellations) signal.cancel();
        locationCancellations.clear();
        if (!locationUpdatesStarted) return;
        locationUpdatesStarted = false;
        if (getContext() == null) return;
        LocationManager manager = (LocationManager) getContext().getApplicationContext().getSystemService(Context.LOCATION_SERVICE);
        if (manager == null) return;
        try {
            LocationManagerCompat.removeUpdates(manager, locationListener);
        } catch (Exception ignored) {
            // Если уже снято — ничего страшного.
        }
    }

    /** Новые координаты от системы: обновляем метку пользователя. */
    private void handleLocationUpdate(Location location) {
        if (rootView == null || location == null) return;      // экран уже закрыт — выходим
        if (location.getTime() < lastLocationTime) return;      // старое обновление — пропускаем
        lastLocationTime = location.getTime();
        Point point = new Point(location.getLatitude(), location.getLongitude());
        lastUserPoint = point;
        updateUserMarker(point);
    }

    /** Создаёт или сдвигает метку пользователя; при первом появлении центрирует на ней карту. */
    private void updateUserMarker(Point point) {
        if (userObjects == null) return;
        if (userPlacemark == null) {
            // Иконка: аватар пользователя, а если его нет — синий круг с силуэтом.
            ImageProvider icon = userIconProvider;
            if (icon == null) icon = defaultUserIconProvider();
            if (icon == null) return;
            userPlacemark = userObjects.addPlacemark(point, icon, userIconStyle());
        } else {
            // Метка уже есть — просто двигаем её в новые координаты.
            userPlacemark.setGeometry(point);
        }

        // При первом получении координат плавно приближаем карту к пользователю.
        if (!cameraCenteredOnUser) {
            cameraCenteredOnUser = true;
            mapView.getMap().move(
                    new CameraPosition(point, USER_LOCATION_ZOOM, 0f, 0f),
                    new Animation(Animation.Type.SMOOTH, 0.5f));
        }
    }

    /** Стиль метки пользователя: центр в точке и поверх всех остальных меток. */
    private IconStyle userIconStyle() {
        return new IconStyle().setAnchor(new PointF(0.5f, 0.5f)).setZIndex(USER_MARKER_Z_INDEX);
    }

    // ============================================================================================
    //  АВАТАР ПОЛЬЗОВАТЕЛЯ В МЕТКЕ
    // ============================================================================================

    /** Загружает аватар пользователя по URL и делает из него круглую иконку карты. */
    private void updateAvatar(String url) {
        String normalizedUrl = url == null ? null : url.trim();
        if (normalizedUrl != null && normalizedUrl.isEmpty()) normalizedUrl = null;

        // Если URL не изменился и иконка уже есть — повторно не загружаем.
        if (Objects.equals(normalizedUrl, currentAvatarUrl) && (normalizedUrl == null || userIconProvider != null)) return;

        currentAvatarUrl = normalizedUrl;
        userIconProvider = null;
        applyUserMarkerIcon();

        // Отменяем старую загрузку аватара, если она ещё идёт.
        if (avatarLoadTarget != null) {
            try {
                Glide.with(this).clear(avatarLoadTarget);
            } catch (Exception ignored) {
                // Экран уже закрывается — просто пропускаем.
            }
            avatarLoadTarget = null;
        }
        if (normalizedUrl == null) return; // аватара нет — остаётся стандартная иконка

        Context context = getContext();
        if (context == null) return;
        // Через NetworkModule узнаём полный адрес картинки и куки для доступа к ней.
        NetworkModule network = ((EventsApplication) context.getApplicationContext()).getContainer().getNetwork();
        HttpUrl resolvedUrl = network.resolveImageUrl(normalizedUrl);
        if (resolvedUrl == null) {
            Log.w(TAG, "Cannot resolve user avatar URL: " + normalizedUrl);
            currentAvatarUrl = null;
            return;
        }

        // Готовим модель загрузки для Glide; если нужны куки — добавляем заголовок Cookie.
        List<Cookie> cookies = network.cookiesFor(resolvedUrl);
        Object model;
        if (cookies.isEmpty()) {
            model = resolvedUrl.toString();
        } else {
            StringBuilder cookieHeader = new StringBuilder();
            for (Cookie cookie : cookies) {
                if (cookieHeader.length() > 0) cookieHeader.append("; ");
                cookieHeader.append(cookie.name()).append("=").append(cookie.value());
            }
            model = new GlideUrl(resolvedUrl.toString(),
                    new LazyHeaders.Builder().addHeader("Cookie", cookieHeader.toString()).build());
        }

        int markerSizePx = Math.max(1, (int) (USER_MARKER_SIZE_DP * getResources().getDisplayMetrics().density));
        final String expectedUrl = normalizedUrl;
        CustomTarget<Bitmap> target = new CustomTarget<Bitmap>(markerSizePx, markerSizePx) {
            @Override
            public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                // Экран закрыт или пользователь уже сменился — результат не нужен.
                if (rootView == null || !Objects.equals(currentAvatarUrl, expectedUrl)) return;
                userIconProvider = ImageProvider.fromBitmap(buildUserMarkerBitmap(resource));
                applyUserMarkerIcon();
            }

            @Override
            public void onLoadFailed(@Nullable Drawable errorDrawable) {
                Log.w(TAG, "Failed to load user avatar: " + resolvedUrl);
                if (Objects.equals(currentAvatarUrl, expectedUrl)) {
                    // Не загрузилось — возвращаемся к стандартной иконке.
                    userIconProvider = null;
                    currentAvatarUrl = null;
                    applyUserMarkerIcon();
                }
            }

            @Override
            public void onLoadCleared(@Nullable Drawable placeholder) {
                // Ничего делать не нужно.
            }
        };
        avatarLoadTarget = target;
        Glide.with(this).asBitmap().load(model).into(target);
    }

    /** Применяет текущую иконку (аватар или стандартную) к уже созданной метке пользователя. */
    private void applyUserMarkerIcon() {
        if (userPlacemark == null) {
            // Метки ещё нет — если координаты уже известны, создадим её заново.
            if (lastUserPoint != null) updateUserMarker(lastUserPoint);
            return;
        }
        ImageProvider icon = userIconProvider;
        if (icon == null) icon = defaultUserIconProvider();
        if (icon == null) return;
        userPlacemark.setIcon(icon, userIconStyle());
    }

    /** Стандартная иконка пользователя (синий круг с силуэтом), кэшируется после первого создания. */
    private ImageProvider defaultUserIconProvider() {
        if (defaultIconProvider != null) return defaultIconProvider;
        if (getContext() == null) return null;
        defaultIconProvider = ImageProvider.fromBitmap(buildUserMarkerBitmap(null));
        return defaultIconProvider;
    }

    /**
     * Рисует круглую иконку пользователя.
     * Если аватар передан — он обрезается в круг; если нет — рисуется синий круг с силуэтом человека.
     */
    private Bitmap buildUserMarkerBitmap(@Nullable Bitmap avatar) {
        Context context = requireContext();
        float density = getResources().getDisplayMetrics().density;
        int size = Math.max(1, (int) (USER_MARKER_SIZE_DP * density));
        float border = 3f * density;
        float shadowOffset = 1.5f * density;

        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        float center = size / 2f;
        float radius = center - shadowOffset;

        // 1) Тень под кругом.
        Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadowPaint.setColor(0x33000000);
        canvas.drawCircle(center, center + shadowOffset, radius, shadowPaint);

        // 2) Белая подложка круга.
        Paint whitePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        whitePaint.setColor(Color.WHITE);
        canvas.drawCircle(center, center, radius, whitePaint);

        float innerRadius = radius - border;
        if (avatar != null) {
            // Аватар: берём центральный квадрат картинки и рисуем его внутри круга.
            Path clip = new Path();
            clip.addCircle(center, center, innerRadius, Path.Direction.CW);
            int side = Math.min(avatar.getWidth(), avatar.getHeight());
            int left = (avatar.getWidth() - side) / 2;
            int top = (avatar.getHeight() - side) / 2;
            Rect src = new Rect(left, top, left + side, top + side);
            RectF dst = new RectF(center - innerRadius, center - innerRadius, center + innerRadius, center + innerRadius);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.save();
            canvas.clipPath(clip);
            canvas.drawBitmap(avatar, src, dst, paint);
            canvas.restore();
        } else {
            // Аватара нет: синий круг и белый силуэт человека внутри.
            Paint bluePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            bluePaint.setColor(ContextCompat.getColor(context, R.color.color_accent_blue));
            canvas.drawCircle(center, center, innerRadius, bluePaint);

            Drawable icon = ContextCompat.getDrawable(context, R.drawable.ic_avatar_placeholder);
            if (icon != null) {
                icon = icon.mutate();
                icon.setTint(Color.WHITE);
                int iconSize = (int) (innerRadius * 1.35f);
                int iconLeft = (int) (center - iconSize / 2f);
                icon.setBounds(iconLeft, iconLeft, iconLeft + iconSize, iconLeft + iconSize);
                icon.draw(canvas);
            }
        }

        // 3) Белая обводка круга.
        Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(border);
        strokePaint.setColor(Color.WHITE);
        canvas.drawCircle(center, center, radius - border / 2f, strokePaint);

        // 4) Тонкая тёмная внешняя обводка, чтобы круг не сливался со светлой картой.
        Paint outerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        outerPaint.setStyle(Paint.Style.STROKE);
        outerPaint.setStrokeWidth(density);
        outerPaint.setColor(0x22000000);
        canvas.drawCircle(center, center, radius - density / 2f, outerPaint);

        return bitmap;
    }

    // ============================================================================================
    //  ЖИЗНЕННЫЙ ЦИКЛ И ДОСТУП К ДАННЫМ
    // ============================================================================================

    /** Сохраняем поиск, город и галочку при повороте экрана. */
    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_SEARCH_QUERY, searchQuery);
        outState.putString(STATE_CITY_QUERY, cityQuery);
        outState.putBoolean(STATE_SHOW_PAST_EVENTS, showPastEvents);
    }

    /** При показе экрана запускаем карту и слежение за геолокацией. */
    @Override
    public void onStart() {
        super.onStart();
        if (mapView != null) mapView.onStart();
        if (hasLocationPermission()) startUserLocation();
    }

    /** При уходе с экрана останавливаем карту и геолокацию (экономия батареи). */
    @Override
    public void onStop() {
        stopUserLocation();
        if (mapView != null) mapView.onStop();
        super.onStop();
    }

    /** Когда экран разрушается, освобождаем все ссылки на карту, диалог и загрузки. */
    @Override
    public void onDestroyView() {
        if (eventCardDialog != null) eventCardDialog.dismiss();
        eventCardDialog = null;
        selectedEventCard = null;
        selectedCardEvent = null;
        stopUserLocation();
        if (avatarLoadTarget != null) {
            try {
                Glide.with(this).clear(avatarLoadTarget);
            } catch (Exception ignored) {
                // Экран уже разрушен — пропускаем.
            }
        }
        avatarLoadTarget = null;
        tapListeners.clear();
        eventObjects = null;
        userObjects = null;
        userPlacemark = null;
        cameraCenteredOnUser = false;
        mapView = null;
        rootView = null;
        super.onDestroyView();
    }

    /** Доступ к общему контейнеру приложения (репозитории, сеть, настройки). */
    private AppContainer getContainer() {
        EventsApplication application = (EventsApplication) requireActivity().getApplication();
        return application.getContainer();
    }

    /** Репозиторий мероприятий: через него грузим список, добавляем в календарь и т.д. */
    private com.example.impulse.data.repository.EventRepository getEventRepository() {
        return getContainer().getEventRepository();
    }

    /** Id текущего вошедшего пользователя или -1, если пользователь не определён. */
    private long getCurrentUserId() {
        User user = getCurrentUser();
        return user == null ? -1L : user.getId();
    }

    /** Текущий пользователь из репозитория авторизации. */
    private User getCurrentUser() {
        return getContainer().getAuthRepository().getCurrentUser().getValue();
    }
}
