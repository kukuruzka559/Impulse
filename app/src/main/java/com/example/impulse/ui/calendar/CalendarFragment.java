package com.example.impulse.ui.calendar;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.impulse.EventsApplication;
import com.example.impulse.R;
import com.example.impulse.data.repository.EventRepository;
import com.example.impulse.di.AppContainer;
import com.example.impulse.domain.model.Event;
import com.example.impulse.domain.model.User;
import com.example.impulse.ui.BackgroundTask;
import com.google.android.material.datepicker.MaterialDatePicker;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import kotlin.Unit;

/**
 * Экран "Календарь" (упрощённая версия для защиты).
 *
 * Что умеет экран:
 *  1) показывает один выбранный месяц (по умолчанию — текущий);
 *  2) заголовок "Декабрь, 2026" сверху открывает выбор месяца/даты;
 *  3) ниже — простой список мероприятий этого месяца (без дней без событий);
 *  4) крестик на карточке убирает мероприятие из календаря;
 *  5) кнопка "+" внизу справа открывает экран создания мероприятия.
 *
 * Поиска и фильтра здесь больше нет — только календарь и мероприятия.
 * Вместо сложного RecyclerView с тремя типами строк используется обычный ScrollView
 * и один простой вид карточки item_calendar_event.xml.
 *
 * Библиотеки, которые используются в этом файле:
 *  - android.widget.* — стандартные элементы Android (TextView, LinearLayout);
 *  - com.google.android.material.datepicker.MaterialDatePicker — стандартное окно выбора даты Material;
 *  - androidx.fragment.app.Fragment — базовый класс экрана;
 *  - java.util.Calendar — работа с годом, месяцем и числом;
 *  - java.text.SimpleDateFormat — форматирование даты и времени в красивый текст;
 *  - kotlinx.coroutines / BackgroundTask — выполнение запросов к серверу в фоне.
 */
public class CalendarFragment extends Fragment {

    // Тег, по которому Android находит окно выбора даты после поворота экрана.
    private static final String DATE_PICKER_TAG = "CALENDAR_DATE_PICKER";

    // --- Ссылки на элементы экрана ---
    private View rootView;                  // корневая разметка fragment_calendar.xml
    private TextView tvSelectedMonth;       // заголовок сверху "Декабрь, 2026" (нажатие открывает выбор даты)
    private TextView tvCalendarStatus;      // надпись, когда в месяце нет мероприятий
    private LinearLayout eventsContainer;   // контейнер, куда мы добавляем карточки мероприятий

    // --- Данные экрана ---
    private Calendar selectedMonth;         // первый день выбранного месяца (время обнулено)
    private List<Event> currentEvents = new ArrayList<>(); // все мероприятия из календаря пользователя

    /** Создаём разметку экрана календаря. */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // Надуваем (создаём по XML) разметку fragment_calendar.xml.
        rootView = inflater.inflate(R.layout.fragment_calendar, container, false);
        // Возвращаем готовый экран системе.
        return rootView;
    }

    /** Экран создан: находим элементы, настраиваем выбор месяца и кнопку "+". */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Находим элементы разметки по их id.
        tvSelectedMonth = view.findViewById(R.id.tvSelectedMonth);
        tvCalendarStatus = view.findViewById(R.id.tvCalendarStatus);
        eventsContainer = view.findViewById(R.id.eventsContainer);

        // Берём сегодняшнюю дату.
        selectedMonth = Calendar.getInstance();
        // Нам нужен первый день месяца — число 1.
        selectedMonth.set(Calendar.DAY_OF_MONTH, 1);
        // Обнуляем часы, минуты, секунды и миллисекунды.
        zeroTime(selectedMonth);

        // Нажатие на заголовок "Месяц, год" открывает окно выбора даты.
        tvSelectedMonth.setOnClickListener(v -> showDatePicker());

        // Нажатие на кнопку "+" открывает экран создания мероприятия.
        view.findViewById(R.id.btnAddEvent).setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_calendarFragment_to_createEventFragment));

        // Сразу показываем заголовок и пустой список (данные подгрузятся в onResume).
        showEvents();
    }

    /** Каждый раз при возвращении на экран обновляем мероприятия из репозитория. */
    @Override
    public void onResume() {
        super.onResume();
        // Если разметка уже создана — загружаем свежие данные.
        if (eventsContainer != null) refreshData();
    }

    // ============================================================================================
    //  ЗАГРУЗКА И ПОКАЗ МЕРОПРИЯТИЙ
    // ============================================================================================

    /** Загружает мероприятия календаря текущего пользователя с сервера. */
    private void refreshData() {
        // Узнаём id текущего пользователя.
        final long userId = getCurrentUserId();

        // Если пользователь не определён — календарь пустой.
        if (userId <= 0L) {
            currentEvents = new ArrayList<>();
            showEvents();
            return;
        }

        // В фоне просим репозиторий обновить список мероприятий календаря.
        BackgroundTask.<List<Event>>run(
                continuation -> getEventRepository().refreshCalendarEvents(userId, continuation),
                (result, error) -> {
                    // Если экран уже закрыт — не трогаем его элементы.
                    if (!isAdded() || rootView == null) return;

                    // Если ошибки нет — сохраняем свежий список мероприятий.
                    if (error == null && result != null) {
                        currentEvents = new ArrayList<>(result);
                    } else if (error != null) {
                        // Если произошла ошибка — показываем её текст, а старые данные оставляем.
                        Toast.makeText(requireContext(), userMessage(error), Toast.LENGTH_LONG).show();
                    }

                    // Перерисовываем список на экране.
                    showEvents();
                });
    }

    /** Показывает заголовок месяца и карточки только тех мероприятий, которые попадают в этот месяц. */
    private void showEvents() {
        // Если экран ещё не готов — выходим.
        if (eventsContainer == null || tvSelectedMonth == null) return;

        // Обновляем заголовок "Декабрь, 2026".
        updateHeader();

        // Начало выбранного месяца (первое число, 00:00).
        long monthStart = selectedMonth.getTimeInMillis();
        // Копируем дату и прибавляем один месяц — получаем начало следующего месяца.
        Calendar nextMonth = (Calendar) selectedMonth.clone();
        nextMonth.add(Calendar.MONTH, 1);
        // Конец выбранного месяца (не включая первое число следующего).
        long monthEnd = nextMonth.getTimeInMillis();

        // Создаём список мероприятий, которые начинаются в выбранном месяце.
        List<Event> monthEvents = new ArrayList<>();
        // Перебираем все мероприятия пользователя.
        for (Event event : currentEvents) {
            // Берём время начала мероприятия.
            long start = event.getStartAtMillis();
            // Если мероприятие попало в выбранный месяц — добавляем его в список.
            if (start >= monthStart && start < monthEnd) {
                monthEvents.add(event);
            }
        }

        // Сортируем мероприятия по времени начала: кто раньше — тот выше.
        Collections.sort(monthEvents, (a, b) -> Long.compare(a.getStartAtMillis(), b.getStartAtMillis()));

        // Очищаем контейнер от старых карточек.
        eventsContainer.removeAllViews();

        // Если мероприятий в месяце нет — показываем сообщение и выходим.
        if (monthEvents.isEmpty()) {
            tvCalendarStatus.setText("В этом месяце нет мероприятий");
            tvCalendarStatus.setVisibility(View.VISIBLE);
            return;
        }

        // Если мероприятия есть — прячем сообщение "нет мероприятий".
        tvCalendarStatus.setVisibility(View.GONE);

        // Получаем объект, который создаёт View по XML-разметке.
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        // Для каждого мероприятия создаём карточку и добавляем её в контейнер.
        for (Event event : monthEvents) {
            // Создаём карточку по разметке item_calendar_event.xml.
            View row = inflater.inflate(R.layout.item_calendar_event, eventsContainer, false);
            // Заполняем карточку данными мероприятия.
            bindEventRow(row, event);
            // Добавляем карточку в вертикальный список на экране.
            eventsContainer.addView(row);
        }
    }

    /** Заполняет одну карточку мероприятия в списке календаря. */
    private void bindEventRow(View row, final Event event) {
        // Формат даты: "3 декабря".
        SimpleDateFormat dayFormat = new SimpleDateFormat("d MMMM", new Locale("ru"));
        // Формат времени: "14:00".
        SimpleDateFormat timeFormat = new SimpleDateFormat("H:mm", Locale.getDefault());

        // Показываем дату начала мероприятия.
        ((TextView) row.findViewById(R.id.tvEventDay)).setText(dayFormat.format(new Date(event.getStartAtMillis())));
        // Показываем название мероприятия.
        ((TextView) row.findViewById(R.id.tvEventTitle)).setText(event.getTitle());
        // Собираем время "начало - конец" и показываем его.
        String timeRange = timeFormat.format(new Date(event.getStartAtMillis()))
                + " - " + timeFormat.format(new Date(event.getEndAtMillis()));
        ((TextView) row.findViewById(R.id.tvEventTime)).setText(timeRange);
        // Показываем место проведения.
        ((TextView) row.findViewById(R.id.tvEventLocation)).setText(event.getLocation());

        // Нажатие на крестик удаляет это мероприятие из календаря.
        row.findViewById(R.id.btnRemoveEvent).setOnClickListener(v -> removeEventFromCalendar(event));
    }

    /**
     * Убирает мероприятие из календаря.
     * Своё мероприятие (где пользователь автор) удаляется полностью,
     * чужое — пользователь просто покидает его.
     */
    private void removeEventFromCalendar(Event event) {
        // Узнаём id текущего пользователя.
        final long userId = getCurrentUserId();
        // Без пользователя непонятно, что именно удалять.
        if (userId <= 0L) {
            Toast.makeText(requireContext(), "Не удалось определить текущего пользователя", Toast.LENGTH_LONG).show();
            return;
        }

        // Проверяем, является ли пользователь автором этого мероприятия.
        final boolean isAuthor = event.getAuthorId() == userId;

        // В фоне вызываем delete() для своего мероприятия или leave() для чужого.
        BackgroundTask.<Unit>run(
                continuation -> isAuthor
                        ? getEventRepository().delete(event.getId(), continuation)
                        : getEventRepository().leave(event.getId(), continuation),
                (result, error) -> {
                    // Если произошла ошибка — показываем сообщение и оставляем карточку на месте.
                    if (error != null) {
                        if (!isAdded()) return;
                        String message = error.getMessage() != null && !error.getMessage().trim().isEmpty()
                                ? error.getMessage()
                                : getString(R.string.event_remove_failed);
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                        return;
                    }

                    // Если всё хорошо — убираем мероприятие из локального списка.
                    List<Event> remaining = new ArrayList<>();
                    for (Event item : currentEvents) {
                        if (item.getId() != event.getId()) remaining.add(item);
                    }
                    currentEvents = remaining;

                    // Если экран уже закрыт — выходим.
                    if (!isAdded() || rootView == null) return;

                    // Показываем сообщение об успехе: "удалено" или "удалено из календаря".
                    int messageRes = isAuthor ? R.string.event_deleted : R.string.event_removed_from_calendar;
                    Toast.makeText(requireContext(), getString(messageRes), Toast.LENGTH_LONG).show();

                    // Перерисовываем список без удалённого мероприятия.
                    showEvents();
                });
    }

    /** Достаёт человекочитаемый текст ошибки или общую фразу, если сообщение пустое. */
    private String userMessage(Throwable error) {
        // Если у ошибки есть текст — берём его.
        if (error != null && error.getMessage() != null && !error.getMessage().trim().isEmpty()) {
            return error.getMessage();
        }
        // Иначе возвращаем общую фразу.
        return "Не удалось выполнить запрос.";
    }

    // ============================================================================================
    //  ВЫБОР МЕСЯЦА И ЗАГОЛОВОК
    // ============================================================================================

    /** Открывает стандартное окно выбора даты Material. */
    private void showDatePicker() {
        // Создаём "строителя" окна выбора даты.
        MaterialDatePicker.Builder<Long> builder = MaterialDatePicker.Builder.datePicker();
        // Заголовок окна.
        builder.setTitleText("Выберите дату");
        // Заранее выделяем выбранный месяц (MaterialDatePicker работает с UTC-временем).
        builder.setSelection(toUtcDate(selectedMonth));
        // Собираем окно выбора даты.
        MaterialDatePicker<Long> picker = builder.build();

        // Когда пользователь нажал "ОК" — получаем выбранную дату в миллисекундах.
        picker.addOnPositiveButtonClickListener(selection -> {
            // Если дата почему-то не выбрана — выходим.
            if (selection == null) return;

            // Переводим миллисекунды из UTC в обычный календарь телефона.
            Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utc.setTimeInMillis(selection);

            // Создаём календарь выбранного месяца.
            selectedMonth = Calendar.getInstance();
            // Берём год из выбранной даты.
            selectedMonth.set(Calendar.YEAR, utc.get(Calendar.YEAR));
            // Берём месяц из выбранной даты (0 = январь, 11 = декабрь).
            selectedMonth.set(Calendar.MONTH, utc.get(Calendar.MONTH));
            // Нам нужен первый день месяца.
            selectedMonth.set(Calendar.DAY_OF_MONTH, 1);
            // Обнуляем время.
            zeroTime(selectedMonth);

            // Показываем мероприятия выбранного месяца.
            showEvents();
        });

        // Показываем окно выбора даты поверх экрана.
        picker.show(getParentFragmentManager(), DATE_PICKER_TAG);
    }

    /** Переводит выбранный месяц в миллисекунды UTC (так их понимает MaterialDatePicker). */
    private long toUtcDate(Calendar calendar) {
        // Создаём календарь в часовом поясе UTC.
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        // Очищаем все поля, чтобы не осталось текущего времени.
        utc.clear();
        // Ставим год, месяц и первое число.
        utc.set(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));
        // Возвращаем миллисекунды.
        return utc.getTimeInMillis();
    }

    /** Обновляет заголовок сверху: например, "Декабрь, 2026". */
    private void updateHeader() {
        // Форматируем дату как "месяц, год" по-русски.
        String formatted = new SimpleDateFormat("LLLL, yyyy", new Locale("ru")).format(selectedMonth.getTime());
        // Первую букву делаем заглавной и ставим текст в заголовок.
        tvSelectedMonth.setText(uppercaseFirst(formatted));
    }

    // ============================================================================================
    //  ВСПОМОГАТЕЛЬНЫЕ МЕТОДЫ
    // ============================================================================================

    /** Обнуляет время у даты: остаются только год, месяц и число (00:00:00.000). */
    private static void zeroTime(Calendar calendar) {
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
    }

    /** Делает первую букву строки заглавной ("декабрь" -> "Декабрь"). */
    private static String uppercaseFirst(String value) {
        // Если строка пустая — возвращаем пустую строку.
        if (value == null || value.isEmpty()) return "";
        // Берём первую букву, делаем заглавной и приклеиваем остаток строки.
        return value.substring(0, 1).toUpperCase(new Locale("ru")) + value.substring(1);
    }

    /** Доступ к общему контейнеру приложения (репозитории, сеть, настройки). */
    private AppContainer getContainer() {
        // Application — общий объект приложения, в нём лежит AppContainer.
        EventsApplication application = (EventsApplication) requireActivity().getApplication();
        // Возвращаем контейнер с репозиториями.
        return application.getContainer();
    }

    /** Репозиторий мероприятий: через него грузим календарь и удаляем/покидаем мероприятия. */
    private EventRepository getEventRepository() {
        // Берём репозиторий из контейнера.
        return getContainer().getEventRepository();
    }

    /** Id текущего вошедшего пользователя или -1, если пользователь не определён. */
    private long getCurrentUserId() {
        // Получаем текущего пользователя.
        User user = getCurrentUser();
        // Если пользователя нет — -1, иначе его id.
        return user == null ? -1L : user.getId();
    }

    /** Текущий пользователь из репозитория авторизации. */
    private User getCurrentUser() {
        // getValue() достаёт текущее значение LiveData/потока с пользователем.
        return getContainer().getAuthRepository().getCurrentUser().getValue();
    }
}
