// 백엔드 응답·요청 DTO 와 같은 모양. 필드가 바뀌면 함께 고친다.
// 날짜는 백엔드가 "yyyy-MM-ddTHH:mm:ss" 문자열로 내려준다.

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  hasNext: boolean
}

export type PlaylistRole = 'OWNER' | 'COLLABORATOR' | 'VIEWER'
export type PlaylistSort = 'latest' | 'likes'

// UserResponse
export interface User {
  userId: number
  nickname: string
  provider: string
  createdAt: string
}

// PlaylistSummaryResponse
export interface PlaylistSummary {
  playlistId: number
  ownerId: number
  ownerNickname: string
  title: string
  isPublic: boolean
  likeCount: number
  createdAt: string
}

// PlaylistResponse (생성·수정 응답)
export interface PlaylistInfo extends PlaylistSummary {
  description: string | null
}

// PlaylistTrackResponse
export interface PlaylistTrack {
  trackId: number
  order: number
  externalId: number
  title: string
  artist: string
  album: string | null
  imageUrl: string | null
  previewUrl: string | null
  durationMs: number | null
  addedBy: number | null
  addedAt: string
}

// PlaylistDetailResponse
export interface PlaylistDetail extends PlaylistInfo {
  myRole: PlaylistRole
  liked: boolean
  tracks: PlaylistTrack[]
}

// PlaylistCreateRequest / PlaylistUpdateRequest
export interface PlaylistForm {
  title: string
  description: string
  isPublic: boolean
}

// RankingPlaylistResponse
export interface RankingPlaylist {
  playlistId: number
  title: string
  ownerNickname: string
  // 랭킹 캐시 시점 기준 (최대 30초 늦을 수 있음)
  likeCount: number
}

// RankingResponse
export interface RankingResponse {
  items: RankingPlaylist[]
}

// LikeResponse
export interface LikeResponse {
  playlistId: number
  liked: boolean
  likeCount: number
}

// TrackSearchResponse
export interface TrackSearchResult {
  externalId: number
  title: string
  artist: string
  album: string | null
  imageUrl: string | null
  previewUrl: string | null
  durationMs: number | null
}

// CollaboratorResponse
export interface Collaborator {
  userId: number
  nickname: string
  joinedAt: string
}

// InviteResponse
export interface Invite {
  playlistId: number
  inviteToken: string
  expiresAt: string
}

// InviteInfoResponse
export interface InviteInfo {
  playlistId: number
  title: string
  ownerNickname: string
  expiresAt: string
}

// LibraryResponse
export interface Library {
  libraryId: number
  name: string
}

// TokenResponse
export interface TokenResponse {
  accessToken: string
}

// ErrorResponse
export interface ErrorResponse {
  status: number
  code: string
  message: string
  timestamp: string
}
