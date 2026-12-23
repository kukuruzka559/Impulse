"""Populate a local Impulse backend with fictional demo data (Python 3)."""
import argparse
import http.cookiejar
import json
import secrets
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone


class Client:
    def __init__(self, base):
        self.base = base.rstrip('/') + '/api'
        self.opener = urllib.request.build_opener(
            urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

    def post(self, path, data=None, method='POST'):
        body = json.dumps(data).encode() if data is not None else b''
        req = urllib.request.Request(self.base + path, data=body, method=method,
                                     headers={'Content-Type': 'application/json'})
        try:
            with self.opener.open(req, timeout=20) as response:
                raw = response.read()
                return json.loads(raw) if raw else None
        except urllib.error.HTTPError as exc:
            raise RuntimeError(f'{path}: HTTP {exc.code} {exc.read().decode(errors="replace")}') from exc


PEOPLE = [
    ('Анна', 'Волкова', 'Организую встречи книжного клуба. Люблю городские прогулки.'),
    ('Михаил', 'Орлов', 'Фотограф и любитель велопрогулок.'),
    ('Дарья', 'Соколова', 'Дизайнер. Собираю идеи для творческих встреч.'),
    ('Артём', 'Лебедев', 'Бегаю по утрам и играю в настольные игры.'),
    ('Елена', 'Морозова', 'Читаю, рисую и ищу интересные выставки.'),
    ('Никита', 'Крылов', 'Увлекаюсь музыкой и городскими событиями.'),
    ('Мария', 'Зайцева', 'Помогаю организовывать встречи соседей.'),
    ('Илья', 'Белов', 'Путешествия, кофе и фото на плёнку.'),
]
NEWS = [
    ('Новая встреча книжного клуба', 'В субботу обсудим рассказы и обменяемся рекомендациями. Можно прийти без подготовки!'),
    ('Фотопрогулка по старому городу', 'Собрали маршрут вдоль набережной. Возьмите камеру или телефон, начнём у входа в парк.'),
    ('Открытая мастерская по скетчингу', 'На встрече попробуем быстрые зарисовки. Бумагу и карандаши принесём с собой.'),
    ('Итоги игрового вечера', 'Спасибо всем за партии и новые знакомства. Следующую встречу запланируем на следующей неделе.'),
    ('Утренний бег в парке', 'Собираемся на спокойную пробежку. Темп подберём по участникам.'),
    ('Обмен книгами', 'Принесите книги, которыми готовы поделиться. Встречаемся в читальном зале.'),
]
EVENTS = [
    ('Книжный клуб', 'Обсудим короткую прозу и поделимся находками.', 'Городская библиотека'),
    ('Фотопрогулка', 'Пройдём по набережной и сделаем серию снимков.', 'Вход в городской парк'),
    ('Вечер настольных игр', 'Игры для новичков и опытных участников.', 'Клуб настольных игр'),
    ('Скетчинг в городе', 'Практика быстрых зарисовок на свежем воздухе.', 'Центральная площадь'),
]
MESSAGES = ['Всем привет! Кто сможет прийти на встречу?', 'Я буду, спасибо за организацию!',
            'Отлично! Во сколько собираемся?', 'Предлагаю встретиться у главного входа.',
            'Договорились, до встречи!']


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base-url', default='http://localhost:8080')
    parser.add_argument('--continue-events', action='store_true', help='Create remaining content after a partial run')
    args = parser.parse_args()
    run = secrets.token_hex(4)
    password = secrets.token_urlsafe(18)
    clients, ids = [], []
    phones = set()
    people = ([('Ольга', 'Кузнецова', 'Организую встречи в библиотеке.'),
               ('Павел', 'Захаров', 'Люблю городскую фотографию.'),
               ('Вера', 'Петрова', 'Увлекаюсь рисованием.'),
               ('Денис', 'Фёдоров', 'Играю в настольные игры.'),
               ('Лидия', 'Романова', 'Читаю и посещаю выставки.'),
               ('Олег', 'Смирнов', 'Люблю прогулки по городу.')]
              if args.continue_events else PEOPLE)
    print(f'Пароль новых демоаккаунтов: {password}', flush=True)
    for first, last, description in people:
        phone = '+999' + f'{secrets.randbelow(10**10):010d}'
        while phone in phones:
            phone = '+999' + f'{secrets.randbelow(10**10):010d}'
        phones.add(phone)
        client = Client(args.base_url)
        user = client.post('/auth/register', dict(firstName=first, lastName=last, phone=phone,
                            password=password, email=f'demo-{run}-{len(ids)}@example.com',
                            ))
        client.post('/users/me', dict(firstName=first, lastName=last, description=description), method='PUT')
        ids.append(user['id'])
        clients.append(client)
        print(f'Создан пользователь {first} {last}: {phone}', flush=True)
    for i, client in enumerate(clients):
        for j in ((i + 1) % len(ids), (i + 2) % len(ids)):
            client.post(f'/users/{ids[j]}/follow')
    for i, (title, content) in enumerate([] if args.continue_events else NEWS):
        news = clients[i].post('/news', dict(title=title, content=content))
        for offset in (1, 2, 3):
            clients[(i + offset) % len(ids)].post(f"/news/{news['id']}/likes")
        clients[(i + 1) % len(ids)].post(f"/news/{news['id']}/comments", dict(content='Спасибо! Очень интересно, постараюсь прийти.'))
    now = datetime.now(timezone.utc)
    for i, (title, description, address) in enumerate(EVENTS):
        start = (now + timedelta(days=i * 3 + 2)).replace(tzinfo=None, microsecond=0)
        event = clients[i].post('/events', dict(title=title, description=description, address=address,
            startDateTime=start.isoformat(), endDateTime=(start + timedelta(hours=2)).isoformat(),
            latitude=55.75, longitude=37.62, visibility='PUBLIC'))
        for offset in (1, 2):
            clients[(i + offset) % len(ids)].post(f"/events/{event['id']}/join")
    chat = clients[0].post('/chats/groups', dict(title='Книжный клуб', description='Обсуждаем встречи', memberIds=ids[1:4]))
    for i, message in enumerate(MESSAGES):
        clients[i % 4].post(f"/chats/{chat['id']}/messages", dict(content=message))
    chat = clients[4].post(f'/chats/private/{ids[5]}')
    clients[4].post(f"/chats/{chat['id']}/messages", dict(content='Привет! Ты идёшь на выставку?'))
    clients[5].post(f"/chats/{chat['id']}/messages", dict(content='Да, давай встретимся у входа.'))
    print(f'Готово. Пароль всех созданных демоаккаунтов: {password}')


if __name__ == '__main__':
    main()
