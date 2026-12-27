package com.example.impulse.ui;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import kotlin.coroutines.Continuation;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.jvm.functions.Function2;
import kotlinx.coroutines.BuildersKt;
import kotlinx.coroutines.CoroutineScope;

/**
 * Вспомогательный класс для выполнения запросов к репозиторию в фоне.
 *
 * Зачем он нужен:
 *  - запросы к серверу и базе данных нельзя делать в главном потоке (иначе экран "зависнет");
 *  - методы репозитория в проекте написаны на Kotlin как suspend-функции,
 *    поэтому из Java мы вызываем их через runBlocking внутри отдельного фонового потока;
 *  - после окончания работы результат всегда возвращается в главный поток (Handler),
 *    чтобы можно было безопасно менять кнопки, текст и карту.
 */
public final class BackgroundTask {

    /** Один шаг работы: сюда передаётся suspend-вызов репозитория. */
    public interface Call<T> {
        Object run(Continuation<? super T> continuation);
    }

    /** Кто получит результат: значение или ошибку (одно из двух всегда null). */
    public interface Listener<T> {
        void onDone(T result, Throwable error);
    }

    // Пул фоновых потоков: в нём выполняются все запросы.
    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();

    // Главный поток Android: только в нём можно трогать интерфейс.
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private BackgroundTask() {
        // Утилитарный класс, создавать его объекты не нужно.
    }

    /**
     * Запускает Call в фоне и вызывает Listener в главном потоке.
     */
    public static <T> void run(final Call<T> call, final Listener<T> listener) {
        // Отправляем работу в фоновый поток.
        EXECUTOR.execute(() -> {
            T value = null;          // сюда положим успешный результат
            Throwable error = null;  // сюда положим ошибку, если она случится
            try {
                // runBlocking запускает Kotlin suspend-функцию и ждёт её окончания
                // в этом фоновом потоке. Второй аргумент — сама suspend-функция.
                value = BuildersKt.runBlocking(
                        EmptyCoroutineContext.INSTANCE,
                        new Function2<CoroutineScope, Continuation<? super T>, Object>() {
                            @Override
                            public Object invoke(CoroutineScope scope, Continuation<? super T> continuation) {
                                // Передаём управление нашему вызову репозитория.
                                return call.run(continuation);
                            }
                        }
                );
            } catch (Throwable t) {
                // Любая ошибка (нет сети, сервер вернул ошибку и т.п.) сохраняется.
                error = t;
            }
            // Возвращаемся в главный поток и сообщаем результат слушателю.
            final T finalValue = value;
            final Throwable finalError = error;
            MAIN.post(() -> listener.onDone(finalValue, finalError));
        });
    }
}
