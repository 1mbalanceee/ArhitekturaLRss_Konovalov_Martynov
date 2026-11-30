# Лабораторная работа №3. RESTful веб-сервис

Выполнили:

- Коновалов Павел, группа 6131
- Мартынов Олег, группа 6133

## Предметная область и база проекта

Предметная область: **ювелирный магазин** (сущности `Category` и `Product` со связью один ко многим).
За основу взято приложение из [ЛР2](../LR_02_Spring/README.md) на Spring Boot, Spring Data JPA и PostgreSQL.
Сохранена архитектура ЛР2 с раздельными репозиториями `CategoryRepository` и `ProductRepository`, сфокусированными сервисами `CategoryService` и `ProductService` и отдельным слоем DTO.

## Сравнение JAX-RS и Spring REST

| Критерий | JAX-RS | Spring REST |
| :--- | :--- | :--- |
| Экосистема | Стандарт Jakarta EE, требуется сервер приложений вроде Payara или WildFly | Часть Spring Web MVC, работает на встроенном Tomcat внутри Spring Boot |
| Интеграция с текущим проектом | Хорошо подходит к ЛР1 на EJB, но требует дублировать или переводить сервисный слой | Напрямую подключается к готовым сервисам, репозиториям и валидации из ЛР2 |
| Поддержка JSON и XML | Требует JSON-B и JAXB, а для вставки `xml-stylesheet` приходится писать собственный `MessageBodyWriter` | Достаточно добавить `jackson-dataformat-xml`, выбор формата по `Accept` и `Content-Type` работает автоматически |
| Обработка ошибок | Через отдельные классы `ExceptionMapper` | Единый `@RestControllerAdvice` с короткими обработчиками |
| Тестирование | Сложнее поднимать без контейнера Jakarta EE | Полная поддержка `@WebMvcTest` и `MockMvc` без запуска сервера |

### Аргументация выбора

Для реализации выбран **Spring REST**:
1. В ЛР2 уже построена и проверена чистая архитектура на Spring Boot с раздельными сервисами, репозиториями и DTO, поэтому REST-слой добавляется без переписывания бизнес-логики.
2. Поддержка одновременно JSON и XML реализуется одной зависимостью `jackson-dataformat-xml` без ручного разбора потоков.
3. Добавление инструкции `<?xml-stylesheet type="text/xsl" href="/xsl/catalog.xsl"?>` в начало всех XML-ответов выполняется компактным расширением `MappingJackson2XmlHttpMessageConverter` в `XmlStylesheetConfig`.

## Реализованный REST API

Все эндпоинты поддерживают `application/json` и `application/xml` на входе (`Content-Type`) и на выходе (`Accept`).

### Категории
- `GET /api/categories` : список всех категорий
- `GET /api/categories/{id}` : одна категория по идентификатору
- `GET /api/categories/{id}/products` : список изделий выбранной категории
- `POST /api/categories` : создание категории, возвращает `201 Created` и заголовок `Location`
- `PUT /api/categories/{id}` : обновление категории
- `DELETE /api/categories/{id}` : удаление категории, если в ней нет изделий, возвращает `204 No Content`

### Изделия
- `GET /api/products` : список всех изделий
- `GET /api/products/{id}` : одно изделие по идентификатору
- `POST /api/products` : создание изделия, возвращает `201 Created` и заголовок `Location`
- `PUT /api/products/{id}` : обновление изделия
- `DELETE /api/products/{id}` : удаление изделия, возвращает `204 No Content`

## XSL-преобразование

- Файл стилей размещен в статической части веб-слоя: [catalog.xsl](src/main/resources/static/xsl/catalog.xsl) и доступен по адресу `/xsl/catalog.xsl`.
- При формировании любого XML-ответа `XmlStylesheetConfig` добавляет в начало документа:
  ```xml
  <?xml version="1.0" encoding="UTF-8"?>
  <?xml-stylesheet type="text/xsl" href="/xsl/catalog.xsl"?>
  ```
- При открытии `/api/products` или `/api/categories` в браузере клиент получает XML с подключенным `catalog.xsl` и отображает его как HTML-страницу с таблицами, карточками объектов и ссылками навигации между изделиями, категориями и списками изделий по категории.

## Примеры запросов

Получение списка изделий в JSON и XML:
```shell
curl -H "Accept: application/json" http://localhost:8082/api/products
curl -H "Accept: application/xml" http://localhost:8082/api/products
```

Создание категории через JSON:
```shell
curl -X POST -H "Content-Type: application/json" -H "Accept: application/json" ^
  -d "{\"name\":\"Браслеты\",\"description\":\"Золотые и серебряные браслеты\"}" ^
  http://localhost:8082/api/categories
```

Создание категории через XML:
```shell
curl -X POST -H "Content-Type: application/xml" -H "Accept: application/xml" ^
  -d "<category><name>Подвески</name><description>Золотые подвески</description></category>" ^
  http://localhost:8082/api/categories
```

Удаление категории:
```shell
curl -X DELETE http://localhost:8082/api/categories/5
```

## Запуск и тестирование

Создайте файл `.env` на основе `.env.example`, задайте `POSTGRES_PASSWORD` и запустите:

```shell
docker compose up --build -d
```

После запуска:
- REST API и XSL-представление в браузере: `http://localhost:8082/api/products` и `http://localhost:8082/api/categories`
- Веб-интерфейс из ЛР2: `http://localhost:8082/products`

Запуск тестов локально:
```shell
mvn -B -ntp verify
```
