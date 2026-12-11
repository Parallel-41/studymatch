import { QueryClient } from '@tanstack/react-query'

/**
 * One cache for the server data of all pages. The v1.1 pages (F2–F4) load through it; the v1.0 pages
 * still call the API client directly until they are moved.
 */
export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        retry: 1,
        refetchOnWindowFocus: false,
        staleTime: 30_000,
      },
    },
  })
}
