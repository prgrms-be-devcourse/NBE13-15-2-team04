import { defineConfig, type ProxyOptions } from 'vite'
import react from '@vitejs/plugin-react'

// 백엔드(Spring) 주소. 다른 포트로 띄우면 이 값만 바꾼다.
const BACKEND = 'http://localhost:8080'

const FORWARDED_HEADERS = ['forwarded', 'x-forwarded-host', 'x-forwarded-proto', 'x-forwarded-port', 'x-forwarded-prefix']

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
      // ngrok 이 붙인 X-Forwarded-* 를 지운다. 남아 있으면 백엔드(forwarded strategy: framework)가
      // 요청 주소를 https://<ngrok> 으로 보고, 위에서 바꾼 Origin(localhost:8080)과 달라 CORS 요청으로 막는다.
      for (const name of FORWARDED_HEADERS) proxyReq.removeHeader(name)
    })
  },
}

// 카카오 로그인 시작·콜백은 반대로, 브라우저가 실제로 연 주소(ngrok 등)를 백엔드에 알려 준다.
// 백엔드가 이 값으로 카카오 redirect_uri 의 {baseUrl} 을 만들기 때문에, 카카오 콘솔에 등록한 주소와 같아야 한다.
const toBackendForLogin: ProxyOptions = {
  target: BACKEND,
  changeOrigin: true,
  configure: (proxy) => {
    proxy.on('proxyReq', (proxyReq, req) => {
      const host = req.headers['x-forwarded-host'] ?? req.headers.host
      const proto = req.headers['x-forwarded-proto'] ?? 'http'
      if (host) proxyReq.setHeader('x-forwarded-host', host)
      proxyReq.setHeader('x-forwarded-proto', proto)
    })
  },
}

export default defineConfig({
  plugins: [react()],
  server: {
    allowedHosts: ['.ngrok-free.dev'],
    port: 5173,
    // 5173 이 이미 쓰이면 다른 포트로 몰래 뜨지 않고 바로 실패한다. (ngrok·백엔드 설정이 5173 기준이라서)
    strictPort: true,
    proxy: {
      '/api': toBackend,
      // 카카오 로그인 시작 주소도 백엔드로 넘긴다. 배포 때처럼 같은 출처에서 로그인을 시작하게 된다.
      '/oauth2': toBackendForLogin,
      // 카카오가 돌려보내는 콜백(/login/oauth2/code/kakao). /login/success·/login/fail 은 프론트 화면이라 넘기지 않는다.
      '/login/oauth2': toBackendForLogin,
    },
  },
  // 빌드 결과 미리보기(npm run preview). 개발 서버(5173)와 함께 띄울 수 있도록 다른 포트를 쓴다.
  // 외부 공유(ngrok)는 요청 수가 적은 이쪽으로 연결한다: ngrok http 4173
  // proxy·allowedHosts·strictPort 는 따로 적지 않으면 위 server 설정을 그대로 쓴다.
  preview: {
    port: 4173,
  },
})
