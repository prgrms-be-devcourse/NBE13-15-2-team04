# NBE13-15-2-team04 PPL(Programmers Playlist)

## 서비스 개요

여럿이 함께 만들고, 모두와 나누는 플레이리스트 공유 서비스입니다.

### 배경

기존 음악 서비스의 플레이리스트는 대부분 한 사람이 만들고 나머지는 듣기만 합니다. 친구들과 여행 갈 때 들을 곡을 모으거나 동아리에서 함께 곡 목록을 짜려면 메신저로 곡 제목을 주고받은 뒤 한 사람이 대신 옮겨 적어야 합니다. 이 서비스는 플레이리스트를 여러 사람이 직접 편집할 수 있게 합니다.

### 핵심 기능

- **함께 편집**: 플레이리스트 소유자가 초대 링크를 만들어 공유하면, 링크를 수락한 사람이 편집자가 되어 곡을 추가·삭제하고 순서를 바꿀 수 있습니다. 곡마다 누가 추가했는지 기록됩니다.
- **곡 검색과 추가**: 외부 음악 검색 API(iTunes)로 곡을 찾아 플레이리스트에 담습니다.
- **공개와 탐색**: 플레이리스트를 공개로 두면 누구나 볼 수 있고, 최신순·좋아요순 목록과 좋아요 Top 100 랭킹으로 다른 사람의 플레이리스트를 찾아볼 수 있습니다. 공개 목록에서 제목으로 검색할 수도 있습니다.
- **좋아요와 보관함**: 마음에 드는 플레이리스트에 좋아요를 누르고, 가입할 때 만들어지는 기본 보관함에 담아 둘 수 있습니다.
- **웹 화면과 미리듣기**: 브라우저에서 바로 쓰는 웹 화면(React)을 제공하고, 곡마다 30초 미리듣기와 음량 조절을 지원합니다.

### 사용자 권한

권한은 플레이리스트마다 정해집니다. 같은 사용자도 자신이 만든 플레이리스트에서는 OWNER, 초대받은 플레이리스트에서는 COLLABORATOR입니다.

| 권한 | 설명 | 할 수 있는 일 |
|---|---|---|
| OWNER | 플레이리스트를 만든 사람 | 정보 수정·삭제, 초대 링크 생성, 편집자 내보내기, 곡 편집 |
| COLLABORATOR | 초대 링크를 수락한 편집자 | 곡 추가·삭제·순서 변경, 스스로 나가기 |
| VIEWER | 소유자·편집자가 아닌 사용자 (비로그인 포함) | 공개 플레이리스트 조회, 로그인 시 좋아요·보관함 담기 |

비공개 플레이리스트는 OWNER와 COLLABORATOR만 볼 수 있습니다.

### 기술 구성

| 분류 | 기술 |
|---|---|
| 언어·빌드 | ![Java 21](https://img.shields.io/badge/Java_21-007396?style=for-the-badge&logo=openjdk&logoColor=white) ![Gradle](https://img.shields.io/badge/Gradle-02303A?style=for-the-badge&logo=gradle&logoColor=white) |
| 프레임워크 | ![Spring Boot 4](https://img.shields.io/badge/Spring_Boot_4-6DB33F?style=for-the-badge&logo=springboot&logoColor=white) ![Spring Data JPA](https://img.shields.io/badge/Spring_Data_JPA-6DB33F?style=for-the-badge&logo=spring&logoColor=white) |
| 인증 | ![Spring Security](https://img.shields.io/badge/Spring_Security-6DB33F?style=for-the-badge&logo=springsecurity&logoColor=white) ![Kakao OAuth2](https://img.shields.io/badge/Kakao_OAuth2-FFCD00?style=for-the-badge&logo=kakaotalk&logoColor=000000) ![JWT](https://img.shields.io/badge/JWT-000000?style=for-the-badge&logo=jsonwebtokens&logoColor=white) |
| 외부 API | ![iTunes Search API](https://img.shields.io/badge/iTunes_Search_API-FA243C?style=for-the-badge&logo=applemusic&logoColor=white) |
| 데이터베이스 | ![MySQL 8](https://img.shields.io/badge/MySQL_8-4479A1?style=for-the-badge&logo=mysql&logoColor=white) ![Redis 7](https://img.shields.io/badge/Redis_7-FF4438?style=for-the-badge&logo=redis&logoColor=white) ![Flyway](https://img.shields.io/badge/Flyway-CC0200?style=for-the-badge&logo=flyway&logoColor=white) |
| 문서·테스트 | ![Swagger](https://img.shields.io/badge/Swagger-85EA2D?style=for-the-badge&logo=swagger&logoColor=000000) ![JUnit 5](https://img.shields.io/badge/JUnit_5-25A162?style=for-the-badge&logo=junit5&logoColor=white) ![H2](https://img.shields.io/badge/H2-09476B?style=for-the-badge&logo=h2database&logoColor=white) ![JaCoCo](https://img.shields.io/badge/JaCoCo-C21325?style=for-the-badge) |
| 프론트 | ![React 19](https://img.shields.io/badge/React_19-20232A?style=for-the-badge&logo=react&logoColor=61DAFB) ![Vite](https://img.shields.io/badge/Vite-646CFF?style=for-the-badge&logo=vite&logoColor=white) ![TypeScript](https://img.shields.io/badge/TypeScript-3178C6?style=for-the-badge&logo=typescript&logoColor=white) |
| 협업 | ![GitHub Actions](https://img.shields.io/badge/GitHub_Actions-2088FF?style=for-the-badge&logo=githubactions&logoColor=white) ![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white) |

## 역할 분담

도메인 단위로 나눠 맡았습니다.

| 도메인 | 범위 | 담당자 |
|---|---|---|
| 인증·사용자 | 카카오 OAuth2 로그인, JWT 발급·검증, 토큰 재발급, 내 정보, 웹 화면(프론트) | 허우솔 |
| 플레이리스트·협업 | 플레이리스트 CRUD, 초대, Collaborator 목록·강등·나가기, 권한 검사 | 김지원 |
| 트랙 | iTunes 연동, 곡 검색, 곡 추가·삭제, 순서 변경 | 이상철 |
| 좋아요·랭킹·보관함 | 좋아요, 랭킹 Top 100, 보관함 담기·빼기 | 김아리 |
| 공통 기반 | 공통 응답·예외 처리, Swagger 설정, 저장소 관리 | 허우솔 |

## ERD

테이블 정의는 Flyway 마이그레이션 [`src/main/resources/db/migration`](src/main/resources/db/migration)에 있습니다. (`V1__init.sql` 이 초기 스키마)

```mermaid
erDiagram
    users ||--o{ playlist : "소유"
    users ||--o{ collaborator : "참여"
    users ||--o{ collaborator : "초대함"
    users ||--o{ playlist_like : "좋아요"
    users ||--o{ library : "보유"
    users ||--o{ playlist_track : "추가"
    users ||--o{ playlist_invite : "링크 생성"
    playlist ||--o{ playlist_track : "포함"
    playlist ||--o{ collaborator : "편집자"
    playlist ||--o{ playlist_like : "받음"
    playlist ||--o| playlist_invite : "초대 링크 1개"
    playlist ||--o{ library_playlist : "담김"
    track ||--o{ playlist_track : "수록"
    library ||--o{ library_playlist : "담기"

    users {
        BIGINT id PK
        VARCHAR provider "KAKAO, NAVER, SYSTEM"
        VARCHAR provider_id "provider와 묶어 유니크"
        VARCHAR nickname UK
        VARCHAR email "NULL 허용"
        DATETIME created_at
        DATETIME updated_at
    }
    playlist {
        BIGINT id PK
        BIGINT owner_id FK
        VARCHAR title
        VARCHAR description "NULL 허용"
        BOOLEAN is_public
        INT like_count
        BIGINT source_playlist_id FK "복제용으로 만든 컬럼, 현재 미사용"
        DATETIME created_at
        DATETIME updated_at
        DATETIME deleted_at "NULL이면 삭제되지 않음"
    }
    track {
        BIGINT id PK
        BIGINT external_id UK "iTunes trackId"
        VARCHAR title
        VARCHAR artist
        VARCHAR album "NULL 허용"
        VARCHAR image_url "NULL 허용"
        VARCHAR preview_url "NULL 허용"
        INT duration_ms "NULL 허용"
        DATETIME created_at
    }
    playlist_track {
        BIGINT id PK
        BIGINT playlist_id FK
        BIGINT track_id FK
        INT position "곡 순번 (1부터)"
        BIGINT added_by FK
        DATETIME created_at
    }
    playlist_like {
        BIGINT id PK
        BIGINT user_id FK
        BIGINT playlist_id FK
        DATETIME created_at
    }
    collaborator {
        BIGINT id PK
        BIGINT playlist_id FK
        BIGINT user_id FK
        BIGINT invited_by FK "초대 링크를 만든 OWNER"
        DATETIME created_at
    }
    playlist_invite {
        BIGINT id PK
        BIGINT playlist_id FK,UK
        VARCHAR token UK
        BIGINT created_by FK
        DATETIME expires_at
        DATETIME created_at
    }
    library {
        BIGINT id PK
        BIGINT user_id FK
        VARCHAR name "user_id와 묶어 유니크"
        BOOLEAN is_default
        DATETIME created_at
    }
    library_playlist {
        BIGINT id PK
        BIGINT library_id FK
        BIGINT playlist_id FK
        DATETIME created_at
    }
```

## API 목록

기본 경로는 `/api/v1`입니다. **공개**는 토큰 없이 호출할 수 있고, **로그인**은 유효한 액세스 토큰이 필요합니다. 요청·응답 형식과 에러 코드는 [Swagger](#api-문서-swagger)에서 확인합니다.

| 도메인 | 메서드 | 경로 | 설명 | 권한 | 성공 |
|---|---|---|---|---|---|
| 인증 | GET | `/oauth2/authorization/kakao` | 카카오 로그인 시작. 로그인 후 리프레시 토큰을 HttpOnly 쿠키로 발급하고 프론트 `/login/success`로 이동 (실패 시 `/login/fail?code=`) | 공개 | 302 |
| 인증 | POST | `/api/v1/auth/reissue` | 리프레시 토큰으로 토큰 재발급 (리프레시 토큰도 교체) | 공개 | 200 |
| 인증 | POST | `/api/v1/auth/logout` | 리프레시 토큰 폐기 | 공개 | 204 |
| 사용자 | GET | `/api/v1/users/me` | 내 정보 조회 | 로그인 | 200 |
| 사용자 | PATCH | `/api/v1/users/me` | 닉네임 수정 | 로그인 | 200 |
| 사용자 | GET | `/api/v1/users/me/playlists` | 내가 만든 플레이리스트 | 로그인 | 200 |
| 사용자 | GET | `/api/v1/users/me/collaborations` | 내가 참여 중인 플레이리스트 | 로그인 | 200 |
| 플레이리스트 | POST | `/api/v1/playlists` | 플레이리스트 생성 | 로그인 | 201 |
| 플레이리스트 | GET | `/api/v1/playlists?sort=latest\|likes&q=` | 공개 플레이리스트 목록 (최신순·좋아요순, `q`로 제목 검색 30자 이하) | 공개 | 200 |
| 플레이리스트 | GET | `/api/v1/playlists/ranking` | 좋아요 Top 100 | 공개 | 200 |
| 플레이리스트 | GET | `/api/v1/playlists/{playlistId}` | 상세와 트랙 목록, 내 역할, 좋아요 여부 | 공개면 누구나, 비공개면 OWNER·COLLABORATOR | 200 |
| 플레이리스트 | PATCH | `/api/v1/playlists/{playlistId}` | 제목·설명·공개 여부 수정 | OWNER | 200 |
| 플레이리스트 | DELETE | `/api/v1/playlists/{playlistId}` | 삭제 (소프트 삭제) | OWNER | 204 |
| 트랙 | GET | `/api/v1/tracks/search?q=&limit=` (limit 1~50) | iTunes 곡 검색 | 로그인 | 200 |
| 트랙 | POST | `/api/v1/playlists/{playlistId}/tracks` | 마지막 순서로 곡 추가 | OWNER·COLLABORATOR | 201 |
| 트랙 | DELETE | `/api/v1/playlists/{playlistId}/tracks/{trackId}` | 곡 제거 | OWNER·COLLABORATOR | 204 |
| 트랙 | PATCH | `/api/v1/playlists/{playlistId}/tracks/{trackId}/position` | 순서 변경 | OWNER·COLLABORATOR | 200 |
| 협업 | POST | `/api/v1/playlists/{playlistId}/invites` | 초대 링크 생성·재발급 (이전 링크는 무효) | OWNER | 201 |
| 협업 | GET | `/api/v1/invites/{inviteToken}` | 초대받은 플레이리스트 정보 조회 | 로그인 | 200 |
| 협업 | POST | `/api/v1/invites/{inviteToken}/accept` | 초대 수락, 편집자로 참여 | 로그인 | 201 |
| 협업 | GET | `/api/v1/playlists/{playlistId}/collaborators` | 편집자 목록 | 플레이리스트 조회 권한과 동일 | 200 |
| 협업 | DELETE | `/api/v1/playlists/{playlistId}/collaborators/{userId}` | 편집자 강등 또는 본인 나가기 | OWNER, 또는 본인 | 204 |
| 좋아요 | PUT | `/api/v1/playlists/{playlistId}/like` | 좋아요 (멱등) | 로그인, 볼 수 있는 플레이리스트 (비공개는 OWNER·COLLABORATOR) | 200 |
| 좋아요 | DELETE | `/api/v1/playlists/{playlistId}/like` | 좋아요 취소 (멱등) | 로그인 | 204 |
| 보관함 | GET | `/api/v1/libraries` | 내 보관함 목록 | 로그인 | 200 |
| 보관함 | GET | `/api/v1/libraries/{libraryId}/playlists` | 보관함에 담긴 플레이리스트 | 보관함 주인 | 200 |
| 보관함 | PUT | `/api/v1/libraries/{libraryId}/playlists/{playlistId}` | 보관함에 담기 (멱등) | 보관함 주인, 볼 수 있는 플레이리스트 | 200 |
| 보관함 | DELETE | `/api/v1/libraries/{libraryId}/playlists/{playlistId}` | 보관함에서 빼기 | 보관함 주인 | 204 |

## 로컬 개발 환경 설정

### 1. 데이터베이스 준비 (MySQL)

1. MySQL에 프로젝트용 **빈** 데이터베이스를 생성합니다. (문자셋은 `utf8mb4` 권장)
2. 서버를 실행하면 Flyway가 [`src/main/resources/db/migration`](src/main/resources/db/migration)의 마이그레이션을 순서대로 적용해 테이블을 만듭니다. SQL을 직접 실행할 필요가 없습니다.
   - 적용 이력은 `flyway_schema_history` 테이블에 남고, 다음 실행부터는 새로 추가된 파일만 적용됩니다.
   - 시작할 때 엔티티와 DB 컬럼이 맞는지 검사(`ddl-auto: validate`)해서, 어긋나면 서버가 뜨지 않습니다.

> **Flyway 도입 전에 `schema.sql`로 테이블을 만든 DB**는 이력 테이블이 없어 `Found non-empty schema(s) ... without schema history table` 오류로 시작되지 않습니다. 데이터베이스를 비운 뒤(`DROP DATABASE` → `CREATE DATABASE`) 다시 실행해 주세요.

#### 스키마를 바꿀 때 (팀 규칙)

- 이미 머지된 마이그레이션 파일은 **절대 수정하지 않습니다.** 수정하면 체크섬이 달라져 모든 팀원의 서버가 시작되지 않습니다.
- 변경은 새 파일로 추가합니다: `V{다음 번호}__{설명}.sql` (예: `V2__add_playlist_cover_url.sql`, 밑줄 두 개)
- 다른 브랜치와 번호가 겹치지 않는지 머지 전에 확인합니다. 겹치면 나중에 머지하는 쪽이 번호를 올립니다.
- 테스트(H2)도 같은 마이그레이션으로 테이블을 만들므로, H2와 MySQL에서 모두 동작하는 SQL로 작성합니다.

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

### 3. 카카오 로그인 앱 설정

[카카오 디벨로퍼스](https://developers.kakao.com)에서 앱을 만들고(또는 팀에서 공유받은 앱을 쓰고) 아래를 설정합니다.

- [ ] **카카오 로그인** 활성화
- [ ] **Redirect URI**에 `http://localhost:8080/login/oauth2/code/kakao` 등록 (배포 시 배포 도메인 주소도 추가)
- [ ] **동의항목**에서 닉네임(`profile_nickname`)을 **필수 동의**로 설정
- [ ] **보안 → Client Secret** 코드 발급 후 상태를 **사용함**으로 변경
- [ ] **앱 키**의 **REST API 키**를 확인 (JavaScript 키·Admin 키가 아님)

REST API 키는 `KAKAO_CLIENT_ID`, Client Secret 코드는 `KAKAO_CLIENT_SECRET`에 넣습니다.

### 4. 환경 변수 설정 (`.env`)

DB 접속 정보와 카카오 키는 프로젝트 루트의 `.env` 파일에서 읽어옵니다. `.env`는 Git에 올라가지 않으므로 각자 만들어 주세요.

```properties
DB_URL=jdbc:mysql://localhost:3306/<데이터베이스명>
DB_USERNAME=<사용자명>
DB_PASSWORD=<비밀번호>

# 카카오 로그인 (카카오 개발자 콘솔의 REST API 키, Client Secret)
KAKAO_CLIENT_ID=<REST API 키>
KAKAO_CLIENT_SECRET=<Client Secret>

# 선택: 없으면 application.yaml의 로컬 개발용 기본값을 사용
JWT_SECRET=<32자 이상 임의 문자열>
FRONTEND_URL=http://localhost:5173
CORS_ORIGIN=http://127.0.0.1:5173
COOKIE_ALLOWED_ORIGINS=http://127.0.0.1:5173,http://localhost:8080
COOKIE_SECURE=false
REDIS_HOST=127.0.0.1
REDIS_PORT=6379
```

- `JWT_SECRET`은 32바이트보다 짧으면 실행 시 오류가 발생합니다. 운영 환경에서는 반드시 별도 값으로 설정해 주세요.
- `COOKIE_ALLOWED_ORIGINS`는 리프레시 토큰 쿠키를 쓰는 재발급·로그아웃 요청을 허용할 출처 목록(쉼표 구분)입니다. 프론트 주소는 `CORS_ORIGIN`과 이 값 양쪽에 들어 있어야 합니다.
- `COOKIE_SECURE`는 https 배포 환경에서 `true`로 설정합니다.
- `FRONTEND_URL`은 카카오 로그인 후 브라우저를 돌려보낼 프론트 주소입니다. 프론트를 스프링이 함께 서빙하는 배포 환경에서는 빈 값으로 두면 같은 출처로 이동합니다.

### 5. 실행

```bash
./gradlew bootRun
```

## API 문서 (Swagger)

서버 실행 후 [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)에서 확인합니다.

로그인이 필요한 API를 호출하려면:

1. 브라우저로 [http://localhost:8080/oauth2/authorization/kakao](http://localhost:8080/oauth2/authorization/kakao)에 접속해 카카오 로그인합니다.
   로그인이 끝나면 프론트 주소(`FRONTEND_URL`)로 이동합니다. 프론트를 띄우지 않았다면 연결 오류 화면이 보이지만, 리프레시 토큰 쿠키는 이미 저장된 상태입니다.
2. Swagger에서 `POST /api/v1/auth/reissue`를 실행하고 응답의 `accessToken` 값을 복사합니다. (브라우저가 리프레시 토큰 쿠키를 자동으로 보냅니다)
3. Swagger 우측 상단 **Authorize**에 토큰을 넣습니다. (`Bearer ` 접두사 없이 토큰만)

- 액세스 토큰은 요청 헤더 `Authorization: Bearer <토큰>`으로 보냅니다.
- 리프레시 토큰은 `refreshToken` 쿠키(HttpOnly, `Path=/api/v1/auth`)로 발급되며, 재발급(`POST /api/v1/auth/reissue`)·로그아웃(`POST /api/v1/auth/logout`) 요청에만 브라우저가 자동으로 실어 보냅니다. 프론트에서는 이 두 요청에 `credentials: 'include'`를 지정해야 합니다.

## 테스트

```bash
./gradlew test
```

- 테스트는 `test` 프로필로 실행되어 H2 메모리 DB를 쓰고, Redis는 mock으로 대체합니다. MySQL·Redis를 띄우지 않아도 됩니다.
- 다만 설정 파일이 `.env`를 읽어오므로 **프로젝트 루트에 `.env` 파일은 있어야 합니다.** 내용은 비어 있어도 됩니다.
- 테스트가 끝나면 JaCoCo 커버리지 리포트가 `build/reports/jacoco/test/html/index.html` 에 만들어집니다.
