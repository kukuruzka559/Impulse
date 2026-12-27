package com.example.impulse.ui.calendar;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.impulse.EventsApplication;
import com.example.impulse.R;
import com.example.impulse.data.repository.EventRepository;
import com.example.impulse.di.AppContainer;
import com.example.impulse.domain.model.Event;
import com.example.impulse.domain.model.User;
import com.example.impulse.ui.BackgroundTask;
import com.example.impulse.ui.images.ImpulseImageLoaderKt;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.datepicker.MaterialDatePicker;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

import kotlin.Unit;

/**
 * Экран "Календарь".
 *
 * Что умеет экран:
 *  1) показывает 12 месяцев подряд, начиная с выбранного месяца (по умолчанию — текущий);
 *  2) внутри каждого месяца день за днём, а под датой — карточки мероприятий этого дня;
 *  3) нажатие на "Месяц, год" сверху открывает выбор даты (календарь Material);
 *  4) поиск (лупа в MainActivity) вызывает onSearchQueryChanged() — список фильтруется;
 *  5) крестик/удаление на карточке убирает мероприятие из календаря
 *     (своё мероприятие — удаляет полностью, чужое — покидает его);
 *  6) кнопка "+" внизу справа открывает экран создания мероприятия.
 *
 * Весь код календаря (экран, список, элементы, фильтр, удаление) находится в этом одном файле.
 */
public class CalendarFragment extends Fragment {

    private static final String STATE_SEARCH_QUERY = "calendarSearchQuery";
    private static final String DATE_PICKER_TAG = "CALENDAR_DATE_PICKER";

    // --- Ссылки на элементы экрана ---
    private View rootView;                 // корневая разметка fragment_calendar.xml
    private RecyclerView rvCalendar;       // список "год -> месяц -> день -> мероприятия"
    private TextView tvSelectedMonth;      // заголовок сверху "Декабрь, 2026" (по нажатию открывает выбор даты)
    private TextView tvCalendarStatus;     // надпись "По запросу «...» ничего не найдено"

    // --- Данные экрана ---
    private CalendarAdapter adapter;       // адаптер списка календаря
    private Calendar selectedDate;         // дата, с которой начинается показ (и куда прокручиваем)
    private List<Event> currentEvents = new ArrayList<>(); // мероприятия в календаре пользователя
    private String searchQuery = "";       // текст из строки поиска сверху

    /** Создаём разметку экрана календаря. */
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        rootView = inflater.inflate(R.layout.fragment_calendar, container, false); // надуваем fragment_calendar.xml
        return rootView;                                                           // возвращаем экран системе
    }

    /** Экран создан: находим элементы, настраиваем список, выбор даты и кнопку "+". */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Восстанавливаем текст поиска после поворота экрана.
        if (savedInstanceState != null) {
            searchQuery = savedInstanceState.getString(STATE_SEARCH_QUERY, "");
        }

        // Находим элементы разметки по id.
        rvCalendar = view.findViewById(R.id.rvCalendar);
        tvSelectedMonth = view.findViewById(R.id.tvSelectedMonth);
        tvCalendarStatus = view.findViewById(R.id.tvCalendarStatus);

        // Выбранная дата = сегодняшний день, время обнуляем (нужны только год, месяц, число).
        selectedDate = Calendar.getInstance();
        zeroTime(selectedDate);

        // Создаём адаптер; когда пользователь нажмёт "удалить" на карточке, вызовется removeEventFromCalendar().
        adapter = new CalendarAdapter(this::removeEventFromCalendar);

        // Подключаем список к RecyclerView: вертикальный список + наш адаптер.
        rvCalendar.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvCalendar.setAdapter(adapter);

        // Слушаем прокрутку списка: по первому видимому элементу обновляем заголовок "Месяц, год".
        rvCalendar.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                RecyclerView.LayoutManager manager = rvCalendar.getLayoutManager();
                if (!(manager instanceof LinearLayoutManager)) return;
                int firstVisible = ((LinearLayoutManager) manager).findFirstVisibleItemPosition();
                if (firstVisible != RecyclerView.NO_POSITION) updateHeader(firstVisible);
            }
        });

        // Нажатие на заголовок "Месяц, год" открывает окно выбора даты.
        tvSelectedMonth.setOnClickListener(v -> showDatePicker());

        // Кнопка "+" внизу справа открывает экран создания мероприятия.
        view.findViewById(R.id.btnAddEvent).setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_calendarFragment_to_createEventFragment));

        // Сразу рисуем календарь (пока без мероприятий) и прокручиваем к выбранной дате.
        refreshCalendar(true);
    }

    /** Каждый раз при возвращении на экран обновляем мероприятия из репозитория. */
    @Override
    public void onResume() {
        super.onResume();
        if (adapter != null) refreshData();
    }

    /** Сохраняем поисковый запрос при повороте экрана. */
    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_SEARCH_QUERY, searchQuery);
    }

    // ============================================================================================
    //  ПОИСК (вызывается из MainActivity, где находится строка поиска с лупой)
    // ============================================================================================

    /**
     * Вызывается из MainActivity при вводе текста в строку поиска (лупа).
     * Если запрос пустой — показываем весь календарь, иначе фильтруем и прокручиваем к первому совпадению.
     */
    public void onSearchQueryChanged(String query) {
        // Текст не изменился — ничего не делаем.
        if (Objects.equals(searchQuery, query)) return;
        searchQuery = query == null ? "" : query;
        if (adapter == null) return; // экран ещё не готов

        if (searchQuery.trim().isEmpty()) {
            // Поиск очистили: показываем всё и возвращаемся к выбранной дате.
            refreshCalendar(true);
        } else {
            // Есть поисковый запрос: фильтруем список и прокручиваем к первому подходящему мероприятию.
            refreshCalendar(false);
            scrollToFirstMatchingEvent();
        }
    }

    /** Возвращает текущий текст поиска (MainActivity подставляет его в строку поиска). */
    public String getCurrentSearchQuery() {
        return searchQuery;
    }

    // ============================================================================================
    //  ЗАГРУЗКА И УДАЛЕНИЕ МЕРОПРИЯТИЙ
    // ============================================================================================

    /** Загружает мероприятия календаря текущего пользователя с сервера. */
    private void refreshData() {
        final long userId = getCurrentUserId();
        if (userId <= 0) {
            // Пользователь не определён — календарь пустой.
            currentEvents = new ArrayList<>();
            if (rootView != null) refreshCalendar(false);
            return;
        }

        // Запрос к репозиторию выполняем в фоне через BackgroundTask.
        BackgroundTask.<List<Event>>run(
                continuation -> getEventRepository().refreshCalendarEvents(userId, continuation),
                (result, error) -> {
                    if (!isAdded() || rootView == null) return; // экран уже закрыт
                    if (error == null && result != null) {
                        // Успех: сохраняем свежий список мероприятий.
                        currentEvents = new ArrayList<>(result);
                    } else if (error != null) {
                        // Ошибка: показываем текст ошибки, но старые (кэшированные) данные оставляем.
                        Toast.makeText(requireContext(), userMessage(error), Toast.LENGTH_LONG).show();
                    }
                    refreshCalendar(false); // перерисовываем список
                });
    }

    /**
     * Нажатие на кнопку удаления в карточке мероприятия.
     * Если мероприятие создал сам пользователь — оно удаляется полностью (delete).
     * Если это чужое мероприятие — пользователь просто выходит из него (leave).
     */
    private void removeEventFromCalendar(Event event) {
        final long userId = getCurrentUserId();
        if (userId <= 0) {
            // Без пользователя непонятно, что удалять.
            Toast.makeText(requireContext(), "Не удалось определить текущего пользователя", Toast.LENGTH_LONG).show();
            return;
        }

        final boolean isAuthor = event.getAuthorId() == userId; // true — это своё мероприятие
        BackgroundTask.<Unit>run(
                continuation -> isAuthor
                        ? getEventRepository().delete(event.getId(), continuation) // своё — удаляем
                        : getEventRepository().leave(event.getId(), continuation), // чужое — выходим из него
                (result, error) -> {
                    if (error != null) {
                        // Не получилось — показываем причину и оставляем карточку на месте.
                        if (!isAdded()) return;
                        String message = error.getMessage() != null && !error.getMessage().trim().isEmpty()
                                ? error.getMessage()
                                : getString(R.string.event_remove_failed);
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                        return;
                    }

                    // Успех: убираем мероприятие из локального списка.
                    List<Event> remaining = new ArrayList<>();
                    for (Event item : currentEvents) {
                        if (item.getId() != event.getId()) remaining.add(item);
                    }
                    currentEvents = remaining;
                    if (!isAdded() || rootView == null) return;

                    // Показываем сообщение: "удалено" для своего или "удалено из календаря" для чужого.
                    int messageRes = isAuthor ? R.string.event_deleted : R.string.event_removed_from_calendar;
                    Toast.makeText(requireContext(), getString(messageRes), Toast.LENGTH_LONG).show();

                    // Перерисовываем список без удалённого мероприятия и обновляем данные с сервера.
                    refreshCalendar(false);
                    refreshData();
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
    //  ВЫБОР ДАТЫ И ЗАГОЛОВОК
    // ============================================================================================

    /** Открывает стандартное окно выбора даты Material. */
    private void showDatePicker() {
        // Строим диалог выбора даты; заранее выделяем текущую выбранную дату.
        MaterialDatePicker.Builder<Long> builder = MaterialDatePicker.Builder.datePicker();
        builder.setTitleText("Выберите дату");
        builder.setSelection(toUtcDate(selectedDate));
        MaterialDatePicker<Long> picker = builder.build();

        // Когда пользователь нажал "ОК" — берём выбранную дату, обнуляем время и перерисовываем календарь.
        picker.addOnPositiveButtonClickListener(selection -> {
            if (selection == null) return;
            // Диалог возвращает дату в UTC; переводим её в локальный календарь (год, месяц, число).
            Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utc.setTimeInMillis(selection);
            Calendar local = Calendar.getInstance();
            local.set(Calendar.YEAR, utc.get(Calendar.YEAR));
            local.set(Calendar.MONTH, utc.get(Calendar.MONTH));
            local.set(Calendar.DAY_OF_MONTH, utc.get(Calendar.DAY_OF_MONTH));
            zeroTime(local);
            selectedDate = local;
            refreshCalendar(true); // показываем месяцы с выбранной даты и прокручиваем к ней
        });

        picker.show(getParentFragmentManager(), DATE_PICKER_TAG);
    }

    /** Переводит дату из локального календаря в миллисекунды UTC (как ждёт MaterialDatePicker). */
    private long toUtcDate(Calendar calendar) {
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));
        return utc.getTimeInMillis();
    }

    /** Обновляет заголовок сверху ("Декабрь, 2026") по первому видимому элементу списка. */
    private void updateHeader(int position) {
        if (adapter == null) return;
        CalendarItem item = adapter.getItem(position);
        if (item == null) return;

        Calendar calendar = Calendar.getInstance();
        if (item.type == CalendarItem.TYPE_DAY) {
            // День: берём его дату.
            calendar.setTimeInMillis(item.dateMillis);
        } else if (item.type == CalendarItem.TYPE_MONTH) {
            // Месяц: год и месяц из элемента, число ставим 1 (чтобы месяц не "перепрыгнул").
            calendar.set(Calendar.YEAR, item.year);
            calendar.set(Calendar.MONTH, item.month);
            calendar.set(Calendar.DAY_OF_MONTH, 1);
        } else {
            // Год заголовок не меняет.
            return;
        }
        String formatted = new SimpleDateFormat("LLLL, yyyy", new Locale("ru")).format(calendar.getTime());
        tvSelectedMonth.setText(uppercaseFirst(formatted));
    }

    // ============================================================================================
    //  ПОСТРОЕНИЕ СПИСКА КАЛЕНДАРЯ
    // ============================================================================================

    /**
     * Перерисовывает список календаря.
     * @param scrollToSelectedDate true — прокрутить к выбранной дате (после старта или выбора даты).
     */
    private void refreshCalendar(boolean scrollToSelectedDate) {
        if (adapter == null || tvCalendarStatus == null) return;

        String query = searchQuery.trim();
        // Сначала отбираем мероприятия по поисковому запросу.
        List<Event> matchingEvents = filterCalendarEvents(currentEvents, searchQuery);

        // Если есть запрос и ничего не нашлось — показываем надпись об этом.
        if (!query.isEmpty() && matchingEvents.isEmpty()) {
            tvCalendarStatus.setText("По запросу «" + query + "» ничего не найдено");
            tvCalendarStatus.setVisibility(View.VISIBLE);
        } else {
            tvCalendarStatus.setVisibility(View.GONE);
        }

        // Строим элементы списка: годы, месяцы, дни и мероприятия внутри дней.
        List<CalendarItem> items = buildCalendarItems(matchingEvents);
        adapter.submitList(items);

        // При необходимости прокручиваем к выбранной дате.
        if (scrollToSelectedDate) scrollToDate();
    }

    /** Фильтрует мероприятия по поисковому запросу (название, описание, автор, место). */
    private List<Event> filterCalendarEvents(List<Event> events, String query) {
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) return new ArrayList<>(events); // пустой запрос — показываем всё

        List<Event> filtered = new ArrayList<>();
        for (Event event : events) {
            if (containsIgnoreCase(event.getTitle(), trimmed)
                    || containsIgnoreCase(event.getDescription(), trimmed)
                    || containsIgnoreCase(event.getAuthorName(), trimmed)
                    || containsIgnoreCase(event.getLocation(), trimmed)) {
                filtered.add(event);
            }
        }
        return filtered;
    }

    /** Проверяет, содержит ли строка текст без учёта регистра. */
    private boolean containsIgnoreCase(String text, String part) {
        if (text == null) return false;
        return text.toLowerCase(Locale.ROOT).contains(part.toLowerCase(Locale.ROOT));
    }

    /**
     * Строит полный список элементов календаря на 12 месяцев вперёд:
     * год -> месяц -> каждый день месяца -> мероприятия этого дня.
     */
    private List<CalendarItem> buildCalendarItems(List<Event> matchingEvents) {
        List<CalendarItem> items = new ArrayList<>();

        // Начинаем с первого числа выбранного месяца, время обнуляем.
        Calendar start = (Calendar) selectedDate.clone();
        start.set(Calendar.DAY_OF_MONTH, 1);
        zeroTime(start);

        int previousYear = -1; // чтобы добавлять заголовок года только когда год меняется

        for (int monthOffset = 0; monthOffset < 12; monthOffset++) {
            Calendar monthCalendar = (Calendar) start.clone();
            monthCalendar.add(Calendar.MONTH, monthOffset); // сдвигаем на нужный месяц вперёд
            int year = monthCalendar.get(Calendar.YEAR);
            int month = monthCalendar.get(Calendar.MONTH); // 0 = январь, 11 = декабрь

            // Новый год — добавляем строку-заголовок года.
            if (year != previousYear) {
                items.add(CalendarItem.year(year));
                previousYear = year;
            }
            // Добавляем строку-заголовок месяца.
            items.add(CalendarItem.month(year, month));

            // Сколько дней в этом месяце (28..31).
            int daysInMonth = monthCalendar.getActualMaximum(Calendar.DAY_OF_MONTH);
            for (int day = 1; day <= daysInMonth; day++) {
                Calendar dayCalendar = (Calendar) monthCalendar.clone();
                dayCalendar.set(Calendar.DAY_OF_MONTH, day);
                zeroTime(dayCalendar);
                long dayStart = dayCalendar.getTimeInMillis(); // начало дня

                // Начало следующего дня = граница, до которой ищем мероприятия этого дня.
                Calendar nextDay = (Calendar) dayCalendar.clone();
                nextDay.add(Calendar.DAY_OF_MONTH, 1);
                long dayEnd = nextDay.getTimeInMillis();

                // Отбираем мероприятия, которые пересекаются с этим днём.
                List<Event> dayEvents = new ArrayList<>();
                for (Event event : matchingEvents) {
                    if (event.getStartAtMillis() < dayEnd && event.getEndAtMillis() > dayStart) {
                        dayEvents.add(event);
                    }
                }
                // Сортируем мероприятия дня по времени начала (кто раньше — тот выше).
                Collections.sort(dayEvents, (a, b) -> Long.compare(a.getStartAtMillis(), b.getStartAtMillis()));

                items.add(CalendarItem.day(dayStart, dayEvents));
            }
        }
        return items;
    }

    /** Прокручивает список к первому дню, в котором есть подходящие под поиск мероприятия. */
    private void scrollToFirstMatchingEvent() {
        if (adapter == null || rvCalendar == null) return;
        int target = -1;
        for (int i = 0; i < adapter.getItemCount(); i++) {
            CalendarItem item = adapter.getItem(i);
            if (item.type == CalendarItem.TYPE_DAY && !item.events.isEmpty()) {
                target = i;
                break;
            }
        }
        if (target < 0) return; // подходящих мероприятий нет
        final int position = target;
        // Прокрутку делаем после перерисовки списка.
        rvCalendar.post(() -> {
            rvCalendar.scrollToPosition(position);
            updateHeader(position);
        });
    }

    /** Прокручивает список к выбранной дате (selectedDate). */
    private void scrollToDate() {
        if (adapter == null || rvCalendar == null) return;
        long targetTime = selectedDate.getTimeInMillis();
        int target = -1;
        for (int i = 0; i < adapter.getItemCount(); i++) {
            CalendarItem item = adapter.getItem(i);
            if (item.type == CalendarItem.TYPE_DAY && item.dateMillis == targetTime) {
                target = i;
                break;
            }
        }
        if (target < 0) return;
        final int position = target;
        rvCalendar.post(() -> {
            rvCalendar.scrollToPosition(position);
            updateHeader(position);
        });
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
        if (value == null || value.isEmpty()) return "";
        return value.substring(0, 1).toUpperCase(new Locale("ru")) + value.substring(1);
    }

    /** Доступ к общему контейнеру приложения (репозитории, сеть, настройки). */
    private AppContainer getContainer() {
        EventsApplication application = (EventsApplication) requireActivity().getApplication();
        return application.getContainer();
    }

    /** Репозиторий мероприятий: через него грузим календарь, удаляем и выходим из мероприятий. */
    private EventRepository getEventRepository() {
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

    // ============================================================================================
    //  ЭЛЕМЕНТ СПИСКА КАЛЕНДАРЯ (один класс на три вида строк: год, месяц, день)
    // ============================================================================================

    /**
     * Описывает одну строку списка календаря.
     * type = TYPE_YEAR  — заголовок года (например, "2026");
     * type = TYPE_MONTH — заголовок месяца (например, "Декабрь");
     * type = TYPE_DAY   — строка дня с датой и карточками мероприятий.
     */
    static final class CalendarItem {
        static final int TYPE_YEAR = 0;
        static final int TYPE_MONTH = 1;
        static final int TYPE_DAY = 2;

        final int type;
        final int year;              // используется у года и месяца
        final int month;             // используется у месяца (0..11)
        final long dateMillis;       // используется у дня (начало дня)
        final List<Event> events;    // используется у дня (мероприятия этого дня)

        private CalendarItem(int type, int year, int month, long dateMillis, List<Event> events) {
            this.type = type;
            this.year = year;
            this.month = month;
            this.dateMillis = dateMillis;
            this.events = events;
        }

        /** Строка-заголовок года. */
        static CalendarItem year(int year) {
            return new CalendarItem(TYPE_YEAR, year, 0, 0L, Collections.emptyList());
        }

        /** Строка-заголовок месяца. */
        static CalendarItem month(int year, int month) {
            return new CalendarItem(TYPE_MONTH, year, month, 0L, Collections.emptyList());
        }

        /** Строка дня с мероприятиями. */
        static CalendarItem day(long dateMillis, List<Event> events) {
            return new CalendarItem(TYPE_DAY, 0, 0, dateMillis, events);
        }
    }

    // ============================================================================================
    //  АДАПТЕР СПИСКА КАЛЕНДАРЯ (превращает элементы CalendarItem в строки на экране)
    // ============================================================================================

    /**
     * Адаптер RecyclerView: знает, как нарисовать год, месяц и день,
     * и сообщает экрану, когда пользователь нажал "удалить" на карточке.
     */
    static final class CalendarAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        /** Колбэк для экрана: "пользователь хочет убрать это мероприятие из календаря". */
        interface OnRemoveListener {
            void onRemove(Event event);
        }

        private final List<CalendarItem> items = new ArrayList<>(); // все строки списка
        private final Calendar today = Calendar.getInstance();      // сегодняшняя дата (для подсветки)
        private final OnRemoveListener removeListener;              // кому сообщать об удалении

        CalendarAdapter(OnRemoveListener removeListener) {
            this.removeListener = removeListener;
            zeroTime(today); // сегодня без времени, чтобы сравнивать с началом дня
        }

        /** Заменяет весь список новыми строками и перерисовывает экран. */
        void submitList(List<CalendarItem> newItems) {
            items.clear();
            items.addAll(newItems);
            notifyDataSetChanged();
        }

        /** Возвращает строку по её позиции (нужно экрану для заголовка и прокрутки). */
        CalendarItem getItem(int position) {
            return items.get(position);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        /** Какой тип строки на данной позиции (год / месяц / день). */
        @Override
        public int getItemViewType(int position) {
            return items.get(position).type;
        }

        /** Создаёт "пустую заготовку" строки нужного типа. */
        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            if (viewType == CalendarItem.TYPE_YEAR) {
                return new YearHolder(inflater.inflate(R.layout.item_calendar_year, parent, false));
            }
            if (viewType == CalendarItem.TYPE_MONTH) {
                return new MonthHolder(inflater.inflate(R.layout.item_calendar_month, parent, false));
            }
            return new DayHolder(inflater.inflate(R.layout.item_calendar_day, parent, false));
        }

        /** Заполняет строку данными конкретного элемента. */
        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            CalendarItem item = items.get(position);

            if (holder instanceof YearHolder) {
                // Год: просто пишем число, например "2026".
                ((YearHolder) holder).tvYear.setText(String.valueOf(item.year));
                return;
            }

            if (holder instanceof MonthHolder) {
                // Месяц: название месяца на русском с заглавной буквы ("Декабрь").
                MonthHolder monthHolder = (MonthHolder) holder;
                Calendar calendar = Calendar.getInstance();
                calendar.set(Calendar.YEAR, item.year);
                calendar.set(Calendar.MONTH, item.month);
                calendar.set(Calendar.DAY_OF_MONTH, 1);
                String monthName = new SimpleDateFormat("LLLL", new Locale("ru")).format(calendar.getTime());
                monthHolder.tvMonth.setText(uppercaseFirst(monthName));
                return;
            }

            // День: день недели, число и карточки мероприятий.
            DayHolder dayHolder = (DayHolder) holder;
            Calendar date = Calendar.getInstance();
            date.setTimeInMillis(item.dateMillis); // дата этого дня

            // Например "ПН", "ВТ" — сокращённый день недели заглавными буквами.
            String dayOfWeek = new SimpleDateFormat("EE", new Locale("ru")).format(date.getTime());
            dayHolder.tvDayOfWeek.setText(dayOfWeek.toUpperCase(new Locale("ru")));
            // Число месяца (1..31).
            dayHolder.tvDayNumber.setText(String.valueOf(date.get(Calendar.DAY_OF_MONTH)));

            // Если это сегодня — подсвечиваем число синим кружком с белым текстом.
            if (item.dateMillis == today.getTimeInMillis()) {
                dayHolder.tvDayNumber.setBackgroundResource(R.drawable.bg_calendar_today);
                dayHolder.tvDayNumber.setTextColor(Color.WHITE);
            } else {
                dayHolder.tvDayNumber.setBackground(null);
                dayHolder.tvDayNumber.setTextColor(
                        ContextCompat.getColor(dayHolder.itemView.getContext(), R.color.color_dark_gray));
            }

            // Очищаем контейнер от старых карточек (строки переиспользуются).
            dayHolder.eventsContainer.removeAllViews();

            // Для каждого мероприятия дня создаём карточку и добавляем в контейнер.
            LayoutInflater inflater = LayoutInflater.from(dayHolder.itemView.getContext());
            for (Event event : item.events) {
                View eventView = inflater.inflate(R.layout.item_calendar_agenda_event, dayHolder.eventsContainer, false);
                bindEventCard(eventView, event);
                dayHolder.eventsContainer.addView(eventView);
            }
        }

        /** Заполняет одну карточку мероприятия в дне календаря. */
        private void bindEventCard(View eventView, final Event event) {
            // Картинка мероприятия.
            ImageView eventImage = eventView.findViewById(R.id.ivEventImage);
            ImpulseImageLoaderKt.loadImpulseImage(eventImage, event.getImageUrl(), R.drawable.event_placeholder, false);

            // Название и описание (если описания нет — пишем "Описание отсутствует").
            ((TextView) eventView.findViewById(R.id.tvEventTitle)).setText(event.getTitle());
            String description = event.getDescription();
            String descriptionText = description != null && !description.trim().isEmpty()
                    ? description
                    : "Описание отсутствует";
            ((TextView) eventView.findViewById(R.id.tvEventDescription)).setText(descriptionText);

            // Аватар автора (круглый) и его имя.
            ImageView authorAvatar = eventView.findViewById(R.id.ivAuthorAvatar);
            ImpulseImageLoaderKt.loadImpulseImage(authorAvatar, event.getAuthorAvatarUrl(), R.drawable.ic_avatar_placeholder, true);
            ((TextView) eventView.findViewById(R.id.tvAuthorName)).setText(event.getAuthorName());

            // Время мероприятия: "14:00 - 16:30".
            SimpleDateFormat timeFormat = new SimpleDateFormat("H:mm", Locale.getDefault());
            String timeRange = timeFormat.format(new java.util.Date(event.getStartAtMillis()))
                    + " - " + timeFormat.format(new java.util.Date(event.getEndAtMillis()));
            ((TextView) eventView.findViewById(R.id.tvEventTime)).setText(timeRange);

            // Количество участников.
            ((TextView) eventView.findViewById(R.id.tvEventParticipants))
                    .setText(String.valueOf(event.getParticipantsCount()));

            // Место проведения.
            ((TextView) eventView.findViewById(R.id.tvEventLocation)).setText(event.getLocation());

            // Кнопка удаления из календаря: сообщаем экрану, какое мероприятие убрать.
            MaterialButton removeButton = eventView.findViewById(R.id.btnRemoveEvent);
            removeButton.setOnClickListener(v -> removeListener.onRemove(event));
        }
    }

    /** Заготовка строки года: только текст с годом. */
    static final class YearHolder extends RecyclerView.ViewHolder {
        final TextView tvYear;

        YearHolder(@NonNull View itemView) {
            super(itemView);
            tvYear = itemView.findViewById(R.id.tvYear);
        }
    }

    /** Заготовка строки месяца: только текст с названием месяца. */
    static final class MonthHolder extends RecyclerView.ViewHolder {
        final TextView tvMonth;

        MonthHolder(@NonNull View itemView) {
            super(itemView);
            tvMonth = itemView.findViewById(R.id.tvMonth);
        }
    }

    /** Заготовка строки дня: день недели, число и контейнер для карточек мероприятий. */
    static final class DayHolder extends RecyclerView.ViewHolder {
        final TextView tvDayOfWeek;
        final TextView tvDayNumber;
        final LinearLayout eventsContainer;

        DayHolder(@NonNull View itemView) {
            super(itemView);
            tvDayOfWeek = itemView.findViewById(R.id.tvDayOfWeek);
            tvDayNumber = itemView.findViewById(R.id.tvDayNumber);
            eventsContainer = itemView.findViewById(R.id.eventsContainer);
        }
    }
}
