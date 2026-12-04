package com.team04.playlist.playlist.service;

import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.entity.PlaylistRole;

// 볼 수 있는 플레이리스트와 요청한 사람의 역할. 권한 검사기가 역할을 한 번만 계산해서 같이 돌려줄 때 쓴다
public record ViewablePlaylist(Playlist playlist, PlaylistRole role) {
}