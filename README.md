# NBE13-15-2-team04 PPL(Programmers Playlist)

## 서비스 개요

여럿이 함께 만들고, 모두와 나누는 플레이리스트 공유 서비스입니다.

### 배경

기존 음악 서비스의 플레이리스트는 대부분 한 사람이 만들고 나머지는 듣기만 합니다. 친구들과 여행 갈 때 들을 곡을 모으거나 동아리에서 함께 곡 목록을 짜려면 메신저로 곡 제목을 주고받은 뒤 한 사람이 대신 옮겨 적어야 합니다. 이 서비스는 플레이리스트를 여러 사람이 직접 편집할 수 있게 합니다.

### 핵심 기능

- **함께 편집**: 플레이리스트 소유자가 초대 링크를 만들어 공유하면, 링크를 수락한 사람이 편집자가 되어 곡을 추가·삭제하고 순서를 바꿀 수 있습니다. 곡마다 누가 추가했는지 기록됩니다.
- **곡 검색과 추가**: 외부 음악 검색 API(iTunes)로 곡을 찾아 플레이리스트에 담습니다.
- **공개와 탐색**: 플레이리스트를 공개로 두면 누구나 볼 수 있고, 최신순·좋아요순 목록과 좋아요 Top 100 랭킹으로 다른 사람의 플레이리스트를 찾아볼 수 있습니다.
- **좋아요와 보관함**: 마음에 드는 플레이리스트에 좋아요를 누르고, 이름을 붙인 보관함에 나눠 담아 둘 수 있습니다. 가입하면 기본 보관함이 하나 만들어집니다.

### 사용자 역할

역할은 플레이리스트마다 정해집니다. 같은 사용자도 자신이 만든 플레이리스트에서는 OWNER, 초대받은 플레이리스트에서는 COLLABORATOR입니다.

| 역할 | 설명 | 할 수 있는 일 |
|---|---|---|
| OWNER | 플레이리스트를 만든 사람 | 정보 수정·삭제, 초대 링크 생성, 편집자 내보내기, 곡 편집 |
| COLLABORATOR | 초대 링크를 수락한 편집자 | 곡 추가·삭제·순서 변경 |
| VIEWER | 소유자·편집자가 아닌 사용자 (비로그인 포함) | 공개 플레이리스트 조회, 로그인 시 좋아요·보관함 담기 |

비공개 플레이리스트는 OWNER와 COLLABORATOR만 볼 수 있습니다.

### 기술 구성

Java 21과 Spring Boot 4 기반의 REST API 서버입니다. 로그인은 카카오 소셜 로그인으로 하고 이후 요청은 JWT로 인증합니다. 데이터는 MySQL에 저장하며, Redis는 리프레시 토큰 보관과 좋아요 랭킹 캐시에 사용합니다.

## 로컬 개발 환경 설정

### 1. 데이터베이스 초기화 (MySQL)

1. MySQL에 프로젝트용 데이터베이스를 생성합니다. (문자셋은 `utf8mb4` 권장)
2. 생성한 데이터베이스에서 [`src/main/resources/sql/schema.sql`](src/main/resources/sql/schema.sql)을 실행해 테이블을 만듭니다.
   ```bash
   mysql -u <사용자명> -p <데이터베이스명> < src/main/resources/sql/schema.sql
   ```
   IntelliJ Database 탭이나 MySQL Workbench에서 파일을 열어 실행해도 됩니다.

### 2. Redis 실행

리프레시 토큰 저장과 좋아요 랭킹 캐시에 Redis를 사용합니다. 팀원 모두 같은 버전(Redis 7)을 Docker로 띄워 사용합니다.

```bash
# 처음 한 번: 컨테이너 생성 및 실행
docker run -d --name playlist-redis -p 6379:6379 redis:7

# 이후: 중지된 컨테이너 다시 실행
docker start playlist-redis
```

- 기본 접속 주소는 `127.0.0.1:6379`입니다. 다른 주소·포트를 쓰면 `.env`의 `REDIS_HOST`, `REDIS_PORT`로 바꿔 주세요.
- 연결 확인: `docker exec -it playlist-redis redis-cli ping` → `PONG`이 나오면 정상입니다.

### 3. 환경 변수 설정 (`.env`)

DB 접속 정보는 프로젝트 루트의 `.env` 파일에서 읽어옵니다. `.env`는 Git에 올라가지 않으므로 각자 만들어 주세요.

```properties
DB_URL=jdbc:mysql://localhost:3306/<데이터베이스명>
DB_USERNAME=<사용자명>
DB_PASSWORD=<비밀번호>

# 카카오 로그인 (카카오 개발자 콘솔의 REST API 키, Client Secret)
KAKAO_CLIENT_ID=<REST API 키>
KAKAO_CLIENT_SECRET=<Client Secret>

# 선택: 없으면 application.yaml의 로컬 개발용 기본값을 사용
JWT_SECRET=<32자 이상 임의 문자열>
CORS_ORIGIN=http://127.0.0.1:5173
COOKIE_ALLOWED_ORIGINS=http://127.0.0.1:5173,http://localhost:8080
COOKIE_SECURE=false
REDIS_HOST=127.0.0.1
REDIS_PORT=6379
```

- `JWT_SECRET`은 32바이트보다 짧으면 실행 시 오류가 발생합니다. 운영 환경에서는 반드시 별도 값으로 설정해 주세요.
- `COOKIE_ALLOWED_ORIGINS`는 리프레시 토큰 쿠키를 쓰는 재발급·로그아웃 요청을 허용할 출처 목록(쉼표 구분)입니다. 프론트 주소는 `CORS_ORIGIN`과 이 값 양쪽에 들어 있어야 합니다.
- `COOKIE_SECURE`는 https 배포 환경에서 `true`로 설정합니다.

### 4. 실행

```bash
./gradlew bootRun
```
