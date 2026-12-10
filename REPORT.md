# Анализ байткода JVM

Анализатор читает `.class` из JAR с помощью ASM 9.8, без запуска приложения и загрузки его классов. Он считает глубину наследования внутри JAR, количество объявленных полей и переопределённых методов, а также ABC. Поддерживается байткод до Java 25 включительно.

## Сборка и запуск

Сборка и запуск проверены с JDK 25 и Gradle Wrapper 9.8.0. Запуск из корня репозиория. Команда сборки также запускает тесты.

```bash
./gradlew build
./gradlew run --args="src/main/resources/sample.jar reports/sample.json"
```

Первый аргумент задаёт входной JAR, второй задаёт путь к JSON. По умолчанию отчёт сохраняется в `build/reports/bytecode/<имя-jar>.json`. В консоли выводятся данные по классам и сводка проекта.

## Сравнение Tree API и Visitor API

По умолчанию используется Tree API. Флаг `--visitor` включает обработчики `ClassVisitor` и `MethodVisitor`.

| Режим | Когда собираются метрики класса |
| --- | --- |
| Tree API | ASM сначала строит `ClassNode` со списками полей, методов и инструкций. Сканер затем обходит инструкции для ABC, а в bridge-методах отдельно ищет целевой вызов. |
| Visitor API | Счётчики ABC обновляются при вызове обработчиков ASM. Обработчик вызова метода также запоминает цель bridge. Дерево инструкций в этом режиме не создаётся. |

Оба режима возвращают одинаковые метаданные классов. Наследование и переопределения вычисляются после чтения JAR, когда доступны сведения обо всех классах и интерфейсах архива.

```bash
./gradlew run --args="src/main/resources/sample.jar build/reports/sample-tree.json"
./gradlew run --args="--visitor src/main/resources/sample.jar build/reports/sample-visitor.json"
cmp build/reports/sample-tree.json build/reports/sample-visitor.json
```

На `sample.jar`, `fescar.jar` и `guava.jar` JSON обоих режимов совпал байт в байт.

## Отчёты по примерам

```bash
for jar in sample fescar guava; do
    ./gradlew run --args="src/main/resources/$jar.jar reports/$jar.json"
done
```

| JAR | Классов | Макс. глубина | ABC проекта | Отчёт |
| --- | ---: | ---: | ---: | --- |
| `sample.jar` | 8 | 1 | 36.194 | [sample.json](reports/sample.json) |
| `fescar.jar` | 275 | 4 | 7690.799 | [fescar.json](reports/fescar.json) |
| `guava.jar` | 6375 | 6 | 189394.040 | [guava.json](reports/guava.json) |

В JSON секция `summary` содержит метрики проекта, а массив `classes` содержит метрики отдельных классов. Средние считаются по классам. Проектный ABC вычисляется по суммам A, B и C классов и интерфейсов с байткодом.
