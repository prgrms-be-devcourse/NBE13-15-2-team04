import { defineConfig, type ProxyOptions } from 'vite'
import react from '@vitejs/plugin-react'

// 백엔드(Spring) 주소. 다른 포트로 띄우면 이 값만 바꾼다.
const BACKEND = 'http://localhost:8080'

// 개발 서버(5173)로 들어온 API 요청을 백엔드로 넘긴다.
// 브라우저 입장에서는 프론트와 API가 같은 출처라, 배포(스프링이 프론트를 함께 서빙) 때와 같은 조건으로 개발할 수 있다.
const toBackend: ProxyOptions = {
  target: BACKEND,
  changeOrigin: true,
  // 백엔드는 Origin 헤더로 CORS·쿠키 출처를 검사한다.
  // 프록시를 거친 요청은 백엔드와 같은 출처에서 온 것으로 보이도록 Origin 을 백엔드 주소로 바꾼다.
  configure: (proxy) => {
    proxy.on('proxyReq', (proxyReq) => {
      if (proxyReq.getHeader('origin')) {
        proxyReq.setHeader('origin', BACKEND)
      }
    })
  },
}

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': toBackend,
      // 카카오 로그인 시작 주소도 백엔드로 넘긴다. 배포 때처럼 같은 출처에서 로그인을 시작하게 된다.
      '/oauth2': toBackend,
    },
  },
})
