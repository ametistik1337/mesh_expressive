# Дневник МЭШ Expressive

Быстрый, приватный клиент Московской электронной школы (и региональных дневников МО / Татарстан / колледжи) в дизайн-системе Material Design 3 Expressive с нулевым количеством встроенных трекеров.

[![Последний релиз](https://img.shields.io/github/v/release/ametistik1337/mesh_expressive?label=версия&color=2563EB)](https://github.com/ametistik1337/mesh_expressive/releases/latest)
[![Платформа](https://img.shields.io/badge/Платформа-Android_8.0+-3DDC84.svg)](https://www.android.com/)
[![KMP](https://img.shields.io/badge/Multiplatform-iOS_%7C_Windows_%7C_Linux-0A7EA4.svg)](https://github.com/ametistik1337/mesh_expressive-KMP/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF.svg)](https://kotlinlang.org/)
[![Compose](https://img.shields.io/badge/Jetpack_Compose-Material3_Expressive-4285F4.svg)](https://developer.android.com/jetpack/compose)
[![Трекеры](https://img.shields.io/badge/Трекеры-0-00C853.svg)](https://github.com/ametistik1337)
[![semi vibecoded by gemini](https://img.shields.io/badge/semi--vibecoded-by_gemini-7B1FA2.svg)](https://github.com/ametistik1337)
[![Лицензия](https://img.shields.io/badge/Лицензия-MIT-gray.svg)](LICENSE)

Сборки для iOS, Windows и Linux доступны в мультиплатформенном репозитории [mesh_expressive-KMP](https://github.com/ametistik1337/mesh_expressive-KMP/releases/latest).

---

<p align="center">
  <img src="docs/screenshots/dashboard.png" width="19%" alt="Главный экран" />
  <img src="docs/screenshots/schedule.png" width="19%" alt="Расписание" />
  <img src="docs/screenshots/homework.png" width="19%" alt="Домашние задания" />
  <img src="docs/screenshots/marks.png" width="19%" alt="Оценки" />
  <img src="docs/screenshots/services.png" width="19%" alt="Школьные сервисы" />
</p>

<p align="center">
  <img src="docs/screenshots/liquid_glass.png" width="19%" alt="Режим жидкого стекла" />
  <img src="docs/screenshots/rating.png" width="19%" alt="Рейтинг класса" />
  <img src="docs/screenshots/tournaments.png" width="19%" alt="Турниры на звёзды" />
  <img src="docs/screenshots/cdz_native.png" width="19%" alt="Нативный решатель ЦДЗ" />
  <img src="docs/screenshots/privacy.png" width="19%" alt="Режим скрытия личных данных" />
</p>

---

## Функционал

### Оценки и аттестация
- Честный расчет общего и средневзвешенного GPA без скрытых скруглений API.
- Учет истекших точек в текущем среднем балле и в истории дат.
- Отображение замененных точек со звездочкой `*` и история изменений оценки в шторке урока.
- Динамический переключатель периодов (M3 Connected Buttons) с автоопределением активной четверти или семестра.
- Корректное отображение четвертной аттестации (выставленные итоговые отметки относятся к завершенному периоду).
- Поддержка нечисловых зачетов: «З» (Зачтено), «А» (Аттестован), «ОСВ» (Освобожден), «Н/А» (Не аттестован).
- Калькулятор оценок с настраиваемым порогом «пятёрки» и расчетом количества пятерок до целевого среднего балла.

### Расписание и уроки
- Календарная сетка занятий с переключением дней недели через Connected Button Group и фильтром внеурочной деятельности.
- Интерактивная шторка урока с темой, кабинетом, учителем, прикрепленными тестами и шкалой успеваемости класса.
- Прикрепление фото работы к уроку прямо из шторки: выбор из галереи, съёмка с камеры или генерация реалистичного повреждённого JPEG-файла с EXIF-метаданными камеры.
- Точные секунды выставления оценок и дедлайнов.
- Автоматический расчет производственного календаря и шторка графика каникул.

### Домашние задания и ЦДЗ
- Компактный список заданий с настраиваемыми вкладками («На сегодня», «На завтра», «Все», «Прошлые», «Активные», «с ЦДЗ») и выбором вкладки по умолчанию.
- Нативный решатель тестов ЦДЗ без перехода в браузер, копирование ответов на экране результатов и встроенный ИИ-помощник (в нативном экране и в WebView).
- Загрузка решений (фото, документы) через официальный эндпоинт вложений с системным пикером файлов.

### Рейтинг класса
- Деанонимизация и отображение участников школьного рейтинга по параллели и отдельным предметам.
- Динамика позиции ученика в рейтинге и инспектор профилей.

### Школьные сервисы
- Баланс карты питания «Москвёнок» и поддержка школьных карт «Обркарта» (Татарстан), лимиты трат и история операций.
- Точное время прохода через турникеты и активные медицинские справки из системы ЕМИАС.
- Портфолио: дипломы, грамоты и олимпиады по категориям и этапам (от школьного до заключительного).
- Геймификация: звёздные турниры с заданиями, витрина наград, сдача тестов за звезды и отправка подарков одноклассникам.

### Интерфейс, приватность и автономность
- Стиль «Жидкое стекло» (Liquid Glass) с кастомными обоями, динамическими шрифтами и тонкой настройкой размера шрифта и карточек.
- Режим скрытия личных данных (двойной клик по имени): шторка категорий (имя и аватар, школа и класс, уроки, ДЗ, оценки) с быстрыми пресетами и кнопкой мгновенного отключения.
- Кастомное отображаемое имя профиля и поддержка родительского аккаунта (переключение между детьми).
- Авторизация и бесшовное обновление сессии через OAuth 2.0 PKCE (`OAuthManager`), поддержка МО (MySchool) и колледжей (ЕПГУ).
- Полнофункциональный офлайн-режим с локальным кэшированием данных в `SessionManager`.
- Полное отсутствие рекламных и трекинговых SDK: вырезаны Yandex AppMetrica, Спутник МЭШ, VK MyTracker, OK Tracer, Sentry APM и Varioqub.

---

## Архитектура и стек

- Язык: Kotlin 2.0
- UI: Jetpack Compose, Material Design 3 Expressive
- Архитектура: MVVM, unidirectional data flow (UDF), Kotlin Coroutines & StateFlow
- Сеть: Retrofit, OkHttp, GSON
- Хранилище: Защищенный локальный кэш (EncryptedSharedPreferences / SessionManager)
- Сборка: Gradle (Kotlin DSL)

---

## Сборка и установка

```bash
git clone https://github.com/ametistik1337/mesh_expressive.git
cd mesh_expressive
./gradlew assembleRelease
```

Готовый APK находится по пути:
`app/build/outputs/apk/release/app-release.apk`
