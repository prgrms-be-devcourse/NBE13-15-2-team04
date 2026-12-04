import { api } from './client.ts'
import type {
  Collaborator,
  Invite,
  InviteInfo,
  Library,
  LikeResponse,
  PageResponse,
  PlaylistDetail,
  PlaylistForm,
  PlaylistInfo,
  PlaylistSort,
  PlaylistSummary,
  PlaylistTrack,
  RankingResponse,
  TrackSearchResult,
  User,
} from './types.ts'

// README 의 API 목록과 1:1 로 맞춘 호출 함수 모음.
const PUBLIC = { auth: false }
const page = (p = 0, size = 20) => `page=${p}&size=${size}`

export const usersApi = {
  me: () => api.get<User>('/api/v1/users/me'),
  updateNickname: (nickname: string) => api.patch<User>('/api/v1/users/me', { nickname }),
  myPlaylists: (p = 0, size = 50) => api.get<PageResponse<PlaylistSummary>>(`/api/v1/users/me/playlists?${page(p, size)}`),
  myCollaborations: (p = 0, size = 50) =>
    api.get<PageResponse<PlaylistSummary>>(`/api/v1/users/me/collaborations?${page(p, size)}`),
}

export const playlistsApi = {
  // q 가 있으면 제목에 그 글자가 들어간 공개 플레이리스트만 (대소문자 무시, 30자 이하). 없으면 전체 공개 목록
  list: (sort: PlaylistSort, p = 0, size = 20, q = '') => {
    const keyword = q.trim()
    const search = keyword ? `&q=${encodeURIComponent(keyword)}` : ''
    return api.get<PageResponse<PlaylistSummary>>(`/api/v1/playlists?sort=${sort}&${page(p, size)}${search}`, PUBLIC)
  },
  ranking: () => api.get<RankingResponse>('/api/v1/playlists/ranking', PUBLIC),
  // 비공개 플레이리스트와 내 역할(myRole)·좋아요 여부 때문에 로그인돼 있으면 토큰을 붙인다.
  detail: (id: number) => api.get<PlaylistDetail>(`/api/v1/playlists/${id}`),
  create: (form: PlaylistForm) => api.post<PlaylistInfo>('/api/v1/playlists', form),
  update: (id: number, form: PlaylistForm) => api.patch<PlaylistInfo>(`/api/v1/playlists/${id}`, form),
  remove: (id: number) => api.delete<void>(`/api/v1/playlists/${id}`),
  like: (id: number) => api.put<LikeResponse>(`/api/v1/playlists/${id}/like`),
  unlike: (id: number) => api.delete<void>(`/api/v1/playlists/${id}/like`),
}

export const tracksApi = {
  search: (q: string, limit = 20) =>
    api.get<TrackSearchResult[]>(`/api/v1/tracks/search?q=${encodeURIComponent(q)}&limit=${limit}`),
  add: (playlistId: number, externalId: number) =>
    api.post<PlaylistTrack>(`/api/v1/playlists/${playlistId}/tracks`, { externalId }),
  remove: (playlistId: number, trackId: number) => api.delete<void>(`/api/v1/playlists/${playlistId}/tracks/${trackId}`),
  // 응답은 순서가 바뀐 뒤의 전체 곡 목록.
  move: (playlistId: number, trackId: number, position: number) =>
    api.patch<PlaylistTrack[]>(`/api/v1/playlists/${playlistId}/tracks/${trackId}/position`, { position }),
}

export const collabApi = {
  collaborators: (playlistId: number) => api.get<Collaborator[]>(`/api/v1/playlists/${playlistId}/collaborators`),
  remove: (playlistId: number, userId: number) =>
    api.delete<void>(`/api/v1/playlists/${playlistId}/collaborators/${userId}`),
  createInvite: (playlistId: number) => api.post<Invite>(`/api/v1/playlists/${playlistId}/invites`),
  inviteInfo: (token: string) => api.get<InviteInfo>(`/api/v1/invites/${encodeURIComponent(token)}`),
  accept: (token: string) => api.post<unknown>(`/api/v1/invites/${encodeURIComponent(token)}/accept`),
}

export const librariesApi = {
  list: () => api.get<PageResponse<Library>>(`/api/v1/libraries?${page(0, 50)}`),
  playlists: (libraryId: number, p = 0) =>
    api.get<PageResponse<PlaylistSummary>>(`/api/v1/libraries/${libraryId}/playlists?${page(p, 50)}`),
  add: (libraryId: number, playlistId: number) => api.put<unknown>(`/api/v1/libraries/${libraryId}/playlists/${playlistId}`),
  remove: (libraryId: number, playlistId: number) =>
    api.delete<void>(`/api/v1/libraries/${libraryId}/playlists/${playlistId}`),
}

// 카카오 로그인 시작 주소. 브라우저가 이 주소로 이동하면 백엔드가 카카오로 보낸다.
export const KAKAO_LOGIN_URL = '/oauth2/authorization/kakao'
