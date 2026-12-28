package com.example.impulse.ui.map;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PointF;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.impulse.EventsApplication;
import com.example.impulse.R;
import com.example.impulse.data.repository.EventRepository;
import com.example.impulse.di.AppContainer;
import com.example.impulse.domain.model.Event;
import com.example.impulse.domain.model.User;
import com.example.impulse.ui.BackgroundTask;
import com.google.android.material.button.MaterialButton;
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
import java.util.Set;

import kotlin.Unit;
import kotlinx.coroutines.flow.FlowKt;

/**
 * Экран "Карта" (упрощённая версия для защиты).
 *
 * Здесь нет поиска, фильтров, аватара и геолокации пользователя.
 * Остались только три понятные вещи:
 *  1) Яндекс.Карта с синими метками мероприятий;
 *  2) нажатие на метку открывает карточку мероприятия внизу экрана;
 *  3) в карточке одну кнопку — "Добавить в календарь".
 *
 * Библиотеки, которые используются в этом файле:
 *  - com.yandex.mapkit.* — официальная библиотека Яндекс.Карт (MapView, Point, PlacemarkMapObject и др.);
 *  - com.google.android.material.* — компоненты Material Design (MaterialButton — синяя кнопка);
 *  - androidx.fragment.app.Fragment — базовый класс экрана, который живёт внутри Activity;
 *  - android.graphics.* — стандартные классы Android для рисования картинки метки (Bitmap, Canvas, Paint);
 *  - java.text.SimpleDateFormat — превращает миллисекунды даты в красивый текст вроде "3 декабря, 14:00";
 *  - kotlinx.coroutines.flow.FlowKt — помощник, чтобы прочитать первый список из Kotlin Flow (потока данных).
 */
public class MapFragment extends Fragment {

    /** Ключ, через который другие экраны (профиль, чат, главная) просят открыть конкретное мероприятие. */
    public static final String ARG_EVENT_ID = "eventId";

    // Координаты центра Минска — сюда карта смотрит при первом открытии.
    private static final double DEFAULT_LATITUDE = 53.9006;
    private static final double DEFAULT_LONGITUDE = 27.5590;
    // Масштаб карты: 12 — видно весь город, 16 — улицы и здания рядом.
    private static final float DEFAULT_ZOOM = 12.0f;
    private static final float EVENT_ZOOM = 16.0f;

    // --- Ссылки на элементы экрана ---
    private View rootView;                    // корневая разметка fragment_map.xml
    private MapView mapView;                  // виджет Яндекс.Карты из разметки
    private MapObjectCollection eventObjects; // слой карты, на котором лежат метки мероприятий
    private ImageProvider markerIcon;          // одна готовая картинка синей метки (создаём один раз)

    // --- Данные экрана ---
    private final List<Event> currentEvents = new ArrayList<>(); // мероприятия, загруженные из локальной базы
    private final Set<Long> calendarEventIds = new HashSet<>();  // id мероприятий, которые уже в календаре пользователя
    private final Set<Long> joiningEventIds = new HashSet<>();   // id мероприятий, для которых сейчас идёт запрос "добавить"
    private final List<MapObjectTapListener> tapListeners = new ArrayList<>(); // храним слушатели нажатий, чтобы Android их не удалил

    // --- Карточка мероприятия внизу экрана (лежит прямо в fragment_map.xml) ---
    private View eventCard;                  // сама карточка (MaterialCardView)
    private TextView cardTitle;              // название мероприятия
    private TextView cardDateTime;           // дата и время проведения
    private TextView cardAddress;            // место проведения
    private TextView cardDescription;        // описание мероприятия
    private MaterialButton cardCalendarButton; // кнопка "Добавить в календарь"
    private Event selectedEvent;             // мероприятие, которое сейчас открыто в карточке (или null)
    private Long focusedEventId;             // id мероприятия, к которому камера уже переезжала

    /** Создаём разметку экрана: в fragment_map.xml лежат карта и пустая карточка мероприятия. */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // Надуваем (создаём по XML) разметку карты.
        rootView = inflater.inflate(R.layout.fragment_map, container, false);
        // Находим саму карту по её id из XML.
        mapView = rootView.findViewById(R.id.mapView);
        // Возвращаем готовый экран системе.
        return rootView;
    }

    /** Экран создан: находим элементы карточки и настраиваем карту. */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Находим карточку мероприятия внизу экрана.
        eventCard = view.findViewById(R.id.mapEventCard);
        // Находим тексты внутри карточки.
        cardTitle = view.findViewById(R.id.tvCardTitle);
        cardDateTime = view.findViewById(R.id.tvCardDateTime);
        cardAddress = view.findViewById(R.id.tvCardAddress);
        cardDescription = view.findViewById(R.id.tvCardDescription);
        // Находим кнопку добавления в календарь.
        cardCalendarButton = view.findViewById(R.id.btnCardCalendar);

        // Нажатие на крестик просто прячет карточку.
        view.findViewById(R.id.btnCloseCard).setOnClickListener(v -> hideEventCard());

        // Нажатие на кнопку календаря добавляет открытое мероприятие в календарь.
        cardCalendarButton.setOnClickListener(v -> {
            // Проверяем, что карточка действительно открыта и в ней есть мероприятие.
            if (selectedEvent != null) {
                // Запускаем добавление в календарь.
                addEventToCalendar(selectedEvent);
            }
        });

        // Настраиваем начальную позицию камеры и создаём слой для меток.
        setupMap();
    }

    /** Каждый раз при возвращении на экран обновляем мероприятия и календарь с сервера. */
    @Override
    public void onResume() {
        super.onResume();
        // Загружаем список "я участвую" и все мероприятия.
        refreshAll();
    }

    /** При показе экрана сообщаем Яндекс.Карте, что она снова активна. */
    @Override
    public void onStart() {
        super.onStart();
        // Без этого вызова карта может не отрисоваться.
        if (mapView != null) mapView.onStart();
    }

    /** При уходе с экрана останавливаем карту, чтобы она не тратила батарею. */
    @Override
    public void onStop() {
        // Сообщаем карте, что экран скрылся.
        if (mapView != null) mapView.onStop();
        super.onStop();
    }

    /** Когда экран закрывается, освобождаем ссылки на карту и карточку. */
    @Override
    public void onDestroyView() {
        // Прячем карточку, если она была открыта.
        if (eventCard != null) eventCard.setVisibility(View.GONE);
        // Забываем все элементы экрана (так меньше шансов получить утечку памяти).
        eventCard = null;
        cardTitle = null;
        cardDateTime = null;
        cardAddress = null;
        cardDescription = null;
        cardCalendarButton = null;
        selectedEvent = null;
        // Очищаем список слушателей нажатий.
        tapListeners.clear();
        // Забываем слой карты и картинку метки.
        eventObjects = null;
        markerIcon = null;
        // Забываем сам виджет карты и корневую разметку.
        mapView = null;
        rootView = null;
        super.onDestroyView();
    }

    // ============================================================================================
    //  КАРТА И МЕТКИ
    // ============================================================================================

    /** Настраиваем карту: ставим камеру на Минск и создаём слой для меток. */
    private void setupMap() {
        // Получаем объект карты у виджета MapView.
        Map map = mapView.getMap();
        // Перемещаем камеру в центр Минска с масштабом 12.
        map.move(new CameraPosition(new Point(DEFAULT_LATITUDE, DEFAULT_LONGITUDE), DEFAULT_ZOOM, 0f, 0f));
        // Создаём отдельный слой объектов: его можно очищать и рисовать метки заново.
        eventObjects = map.getMapObjects().addCollection();
    }

    /** Рисует простую синюю метку (белый круг, синий круг и белая точка в центре). */
    private ImageProvider getMarkerIcon() {
        // Если картинка уже создана — возвращаем её, чтобы не рисовать каждый раз заново.
        if (markerIcon != null) return markerIcon;

        // Получаем плотность экрана, чтобы размер метки был одинаковым на разных телефонах.
        float density = getResources().getDisplayMetrics().density;
        // Размер картинки — 30 dp в пикселях.
        int size = Math.max(1, (int) (30f * density));

        // Создаём пустую прозрачную картинку нужного размера.
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        // Создаём "холст", на котором будем рисовать.
        Canvas canvas = new Canvas(bitmap);
        // Центр картинки по X и Y.
        float center = size / 2f;

        // Создаём кисть для рисования кругов.
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        // 1) Рисуем белый внешний круг (он будет тонкой обводкой метки).
        paint.setColor(Color.WHITE);
        canvas.drawCircle(center, center, center, paint);

        // 2) Рисуем синий круг внутри белого (основной цвет метки).
        paint.setColor(ContextCompat.getColor(requireContext(), R.color.color_accent_blue));
        canvas.drawCircle(center, center, center - 2f * density, paint);

        // 3) Рисуем маленькую белую точку в центре метки.
        paint.setColor(Color.WHITE);
        canvas.drawCircle(center, center, 4f * density, paint);

        // Превращаем нарисованную картинку в формат, понятный Яндекс.Карте.
        markerIcon = ImageProvider.fromBitmap(bitmap);
        // Возвращаем готовую иконку.
        return markerIcon;
    }

    /** Полностью перерисовывает метки мероприятий на карте. */
    private void showEventMarkers() {
        // Если карта ещё не готова — выходим.
        if (eventObjects == null || getContext() == null) return;

        // Удаляем старые метки с карты.
        eventObjects.clear();
        // Удаляем старые слушатели нажатий.
        tapListeners.clear();
        // Получаем картинку метки (один раз рисуем и потом используем повторно).
        ImageProvider icon = getMarkerIcon();

        // Перебираем все загруженные мероприятия.
        for (Event event : currentEvents) {
            // Берём координаты мероприятия.
            Double latitude = event.getLatitude();
            Double longitude = event.getLongitude();
            // Если координат нет — поставить мероприятие на карту нельзя, пропускаем его.
            if (latitude == null || longitude == null) continue;

            // Создаём новую метку на слое карты.
            PlacemarkMapObject placemark = eventObjects.addPlacemark();
            // Ставим метку в точку мероприятия.
            placemark.setGeometry(new Point(latitude, longitude));
            // Задаём иконку метки и ставим якорь ровно в центр картинки.
            placemark.setIcon(icon, new IconStyle().setAnchor(new PointF(0.5f, 0.5f)));

            // Создаём слушатель нажатия на эту метку.
            MapObjectTapListener listener = new MapObjectTapListener() {
                @Override
                public boolean onMapObjectTap(@NonNull MapObject mapObject, @NonNull Point point) {
                    // При нажатии открываем карточку именно этого мероприятия.
                    showEventCard(event);
                    // true означает "нажатие обработано".
                    return true;
                }
            };
            // Сохраняем слушатель в список, чтобы сборщик мусора его не удалил.
            tapListeners.add(listener);
            // Привязываем слушатель к метке (WeakReference — слабая ссылка, как требует Яндекс.Карта).
            placemark.addTapListener(new WeakReference<>(listener));
        }
    }

    // ============================================================================================
    //  КАРТОЧКА МЕРОПРИЯТИЯ
    // ============================================================================================

    /** Заполняет нижнюю карточку данными мероприятия и показывает её. */
    private void showEventCard(Event event) {
        // Если карточки нет (экран уже закрыт) — выходим.
        if (eventCard == null) return;

        // Запоминаем, какое мероприятие открыто в карточке.
        selectedEvent = event;

        // Записываем название мероприятия.
        cardTitle.setText(event.getTitle());

        // Формат даты: "3 декабря".
        SimpleDateFormat dateFormat = new SimpleDateFormat("d MMMM", new Locale("ru"));
        // Формат времени: "14:00".
        SimpleDateFormat timeFormat = new SimpleDateFormat("H:mm", Locale.getDefault());
        // Собираем дату начала.
        String dateText = dateFormat.format(new Date(event.getStartAtMillis()));
        // Собираем время начала и конца через дефис.
        String timeText = timeFormat.format(new Date(event.getStartAtMillis()))
                + " - " + timeFormat.format(new Date(event.getEndAtMillis()));
        // Показываем в карточке дату и время.
        cardDateTime.setText(dateText + ", " + timeText);

        // Показываем место проведения.
        cardAddress.setText(event.getLocation());

        // Берём описание мероприятия.
        String description = event.getDescription();
        // Если описание пустое — прячем этот текст, а если есть — показываем.
        if (description == null || description.trim().isEmpty()) {
            cardDescription.setVisibility(View.GONE);
        } else {
            cardDescription.setVisibility(View.VISIBLE);
            cardDescription.setText(description);
        }

        // Обновляем кнопку календаря под это мероприятие.
        updateCalendarButton();
        // Делаем карточку видимой.
        eventCard.setVisibility(View.VISIBLE);
    }

    /** Прячет карточку мероприятия и забывает выбранное мероприятие. */
    private void hideEventCard() {
        // Скрываем карточку, если она существует.
        if (eventCard != null) eventCard.setVisibility(View.GONE);
        // Сбрасываем выбранное мероприятие.
        selectedEvent = null;
    }

    /** Проверяет, находится ли мероприятие в календаре пользователя. */
    private boolean isEventInCalendar(Event event) {
        // Мероприятие в календаре, если его id пришёл с сервера или пользователь сам является автором.
        return calendarEventIds.contains(event.getId()) || event.getAuthorId() == getCurrentUserId();
    }

    /** Обновляет надпись и цвет кнопки "Добавить в календарь" / "В календаре". */
    private void updateCalendarButton() {
        // Если карточка не открыта или экран уже откреплён — ничего не делаем.
        if (selectedEvent == null || cardCalendarButton == null || !isAdded()) return;

        // Узнаём, есть ли уже мероприятие в календаре.
        boolean inCalendar = isEventInCalendar(selectedEvent);
        // Узнаём, идёт ли сейчас запрос добавления.
        boolean joining = joiningEventIds.contains(selectedEvent.getId());

        // Кнопку можно нажимать, только если мероприятие ещё не добавлено и запрос не выполняется.
        cardCalendarButton.setEnabled(!inCalendar && !joining);

        // Если мероприятие уже в календаре — показываем серую кнопку "В календаре".
        if (inCalendar) {
            cardCalendarButton.setText(R.string.event_in_calendar);
            cardCalendarButton.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.color_secondary_button_background)));
            cardCalendarButton.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_dark_gray));
        } else {
            // Если ещё не в календаре — показываем синюю кнопку "Добавить в календарь".
            cardCalendarButton.setText(R.string.event_add_to_calendar);
            cardCalendarButton.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.color_accent_blue)));
            cardCalendarButton.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_white));
        }
    }

    /** Добавляет выбранное мероприятие в календарь через сервер. */
    private void addEventToCalendar(Event event) {
        // Если мероприятия нет — выходим.
        if (event == null) return;

        // Запоминаем id мероприятия.
        long id = event.getId();

        // Если уже в календаре или запрос уже идёт — второй раз не отправляем.
        if (isEventInCalendar(event) || joiningEventIds.contains(id)) return;

        // Помечаем мероприятие как "сейчас добавляется".
        joiningEventIds.add(id);
        // Сразу делаем кнопку неактивной, чтобы нельзя было нажать дважды.
        updateCalendarButton();

        // Запускаем запрос join() в фоне через наш помощник BackgroundTask.
        BackgroundTask.<Unit>run(
                // suspend-функция репозитория: отправляет запрос на сервер и добавляет пользователя в мероприятие.
                continuation -> getEventRepository().join(id, continuation),
                // Этот код выполнится на главном потоке, когда запрос закончится.
                (result, error) -> {
                    // Если ошибки нет — запоминаем, что мероприятие теперь в календаре.
                    if (error == null) calendarEventIds.add(id);
                    // В любом случае снимаем пометку "идёт запрос".
                    joiningEventIds.remove(id);
                    // Если экран уже закрыт — дальше не работаем.
                    if (!isAdded()) return;

                    // Обновляем кнопку (при ошибке она снова станет активной).
                    updateCalendarButton();

                    // Готовим текст сообщения: успех, текст ошибки или стандартная фраза.
                    String message;
                    if (error == null) {
                        message = getString(R.string.event_joined);
                    } else if (error.getMessage() != null && !error.getMessage().trim().isEmpty()) {
                        message = error.getMessage();
                    } else {
                        message = getString(R.string.event_join_failed);
                    }
                    // Показываем сообщение пользователю.
                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();

                    // Если добавление прошло успешно — обновляем данные с сервера.
                    if (error == null) refreshAll();
                });
    }

    // ============================================================================================
    //  ЗАГРУЗКА ДАННЫХ
    // ============================================================================================

    /** Загружает список календаря пользователя, а затем все мероприятия. */
    private void refreshAll() {
        // Узнаём id текущего пользователя.
        long userId = getCurrentUserId();

        // Если пользователь не определён — календарь не загружаем, сразу грузим мероприятия.
        if (userId <= 0L) {
            refreshEventsFromServer();
            return;
        }

        // В фоне узнаём, на какие мероприятия пользователь уже записан (id для кнопки "В календаре").
        BackgroundTask.<Set<Long>>run(
                continuation -> getEventRepository().refreshJoined(userId, continuation),
                (result, error) -> {
                    // Если запрос удался и экран ещё жив — сохраняем id мероприятий календаря.
                    if (error == null && result != null && isAdded()) {
                        calendarEventIds.clear();
                        calendarEventIds.addAll(result);
                        // Обновляем кнопку, если карточка открыта.
                        updateCalendarButton();
                    }
                    // Ошибку календаря не показываем, как и раньше, просто грузим мероприятия.
                    refreshEventsFromServer();
                });
    }

    /** Обновляет мероприятия из сети, а потом показывает их из локальной базы. */
    private void refreshEventsFromServer() {
        // В фоне просим репозиторий скачать свежие мероприятия с сервера.
        BackgroundTask.<Unit>run(
                continuation -> getEventRepository().refreshEvents(continuation),
                (result, error) -> {
                    // Если была ошибка — превращаем её в понятный текст, иначе текста ошибки нет.
                    String errorMessage = error == null ? null : userMessage(error);
                    // Показываем мероприятия из локальной базы и сообщение об ошибке (если она была).
                    loadCachedEvents(errorMessage);
                });
    }

    /** Читает мероприятия из локальной базы (кэша) и перерисовывает карту. */
    private void loadCachedEvents(final String errorMessage) {
        // В фоне берём первый список из потока observeEvents() (это данные из Room).
        BackgroundTask.<List<Event>>run(
                continuation -> FlowKt.first(getEventRepository().observeEvents(), continuation),
                (result, error) -> {
                    // Если экран уже закрыт — не трогаем его элементы.
                    if (!isAdded() || rootView == null) return;

                    // Если чтение удалось — заменяем старый список новым.
                    if (error == null && result != null) {
                        currentEvents.clear();
                        currentEvents.addAll(result);
                    }

                    // Если при загрузке с сервера была ошибка — показываем её пользователю.
                    if (errorMessage != null) {
                        Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show();
                    }

                    // Рисуем метки мероприятий.
                    showEventMarkers();
                    // Если экран открыли с eventId (из профиля/чата/главной) — переезжаем к нему.
                    focusRequestedEvent();
                    // Обновляем кнопку календаря, если карточка сейчас открыта.
                    updateCalendarButton();
                });
    }

    /** Если экран открыли с параметром eventId — находит мероприятие, двигает камеру и открывает карточку. */
    private void focusRequestedEvent() {
        // Если аргументов нет — переезжать некуда.
        if (getArguments() == null) return;

        // Читаем id мероприятия из аргументов; -1 значит "не передан".
        long eventId = getArguments().getLong(ARG_EVENT_ID, -1L);
        // Если id нет — выходим.
        if (eventId <= 0L) return;

        // Если на это мероприятие уже наводились — второй раз не делаем.
        if (focusedEventId != null && focusedEventId == eventId) return;

        // Ищем мероприятие по id среди загруженных.
        Event event = findEventById(eventId);
        // Если данные ещё не пришли — попробуем при следующем обновлении.
        if (event == null) return;

        // Берём координаты мероприятия.
        Double latitude = event.getLatitude();
        Double longitude = event.getLongitude();
        // Если координат нет — сообщаем и запоминаем, что уже пытались.
        if (latitude == null || longitude == null) {
            Toast.makeText(requireContext(), R.string.event_no_coordinates, Toast.LENGTH_SHORT).show();
            focusedEventId = eventId;
            return;
        }

        // Запоминаем, что уже навели камеру на это мероприятие.
        focusedEventId = eventId;
        // Перемещаем карту к мероприятию с крупным масштабом.
        mapView.getMap().move(new CameraPosition(new Point(latitude, longitude), EVENT_ZOOM, 0f, 0f));
        // Открываем карточку мероприятия.
        showEventCard(event);
    }

    /** Ищет мероприятие по id в текущем списке. */
    private Event findEventById(long id) {
        // Перебираем все мероприятия.
        for (Event event : currentEvents) {
            // Если id совпал — возвращаем это мероприятие.
            if (event.getId() == id) return event;
        }
        // Если не нашли — возвращаем null.
        return null;
    }

    /** Достаёт человекочитаемый текст ошибки или общую фразу, если сообщение пустое. */
    private String userMessage(Throwable error) {
        // Если у ошибки есть текст — возвращаем его.
        if (error != null && error.getMessage() != null && !error.getMessage().trim().isEmpty()) {
            return error.getMessage();
        }
        // Иначе возвращаем общую фразу.
        return "Не удалось выполнить запрос.";
    }

    // ============================================================================================
    //  ДОСТУП К ДАННЫМ ПРИЛОЖЕНИЯ
    // ============================================================================================

    /** Доступ к общему контейнеру приложения (репозитории, сеть, настройки). */
    private AppContainer getContainer() {
        // Application — это общий объект приложения; в нём лежит AppContainer.
        EventsApplication application = (EventsApplication) requireActivity().getApplication();
        // Возвращаем контейнер с репозиториями.
        return application.getContainer();
    }

    /** Репозиторий мероприятий: через него грузим список и добавляем в календарь. */
    private EventRepository getEventRepository() {
        // Берём репозиторий мероприятий из общего контейнера.
        return getContainer().getEventRepository();
    }

    /** Id текущего вошедшего пользователя или -1, если пользователь не определён. */
    private long getCurrentUserId() {
        // Получаем текущего пользователя.
        User user = getCurrentUser();
        // Если пользователя нет — возвращаем -1, иначе его id.
        return user == null ? -1L : user.getId();
    }

    /** Текущий пользователь из репозитория авторизации. */
    private User getCurrentUser() {
        // getValue() достаёт текущее значение LiveData/потока с пользователем.
        return getContainer().getAuthRepository().getCurrentUser().getValue();
    }
}
