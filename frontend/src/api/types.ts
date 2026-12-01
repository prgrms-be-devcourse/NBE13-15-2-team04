// 백엔드 응답 DTO 와 같은 모양. 필드가 바뀌면 함께 고친다.

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  hasNext: boolean
}

// PlaylistSummaryResponse
export interface PlaylistSummary {
  playlistId: number
  ownerId: number
  ownerNickname: string
  title: string
  isPublic: boolean
  likeCount: number
}

// RankingPlaylistResponse
export interface RankingPlaylist {
  playlistId: number
  title: string
  ownerNickname: string
}

// RankingResponse
export interface RankingResponse {
  items: RankingPlaylist[]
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

export type PlaylistSort = 'latest' | 'likes'
