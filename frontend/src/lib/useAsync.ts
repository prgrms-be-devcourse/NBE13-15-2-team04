import { useCallback, useEffect, useState, type DependencyList, type Dispatch, type SetStateAction } from 'react'

export interface AsyncState<T> {
  data: T | null
  error: unknown
  loading: boolean
  reload: () => void
  setData: Dispatch<SetStateAction<T | null>>
}

// 화면이 열리거나 deps 가 바뀔 때 fn 을 호출해 결과를 들고 있는다.
// 늦게 도착한 이전 요청의 결과는 버린다.
export function useAsync<T>(fn: () => Promise<T>, deps: DependencyList): AsyncState<T> {
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [loading, setLoading] = useState(true)
  const [version, setVersion] = useState(0)

  useEffect(() => {
    let ignore = false
    setLoading(true)
    setError(null)
    fn()
      .then((d) => {
        if (!ignore) setData(d)
      })
      .catch((e) => {
        if (!ignore) setError(e)
      })
      .finally(() => {
        if (!ignore) setLoading(false)
      })
    return () => {
      ignore = true
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, version])

  const reload = useCallback(() => setVersion((v) => v + 1), [])
  return { data, error, loading, reload, setData }
}
