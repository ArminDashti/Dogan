import { ApiError } from './errors'
import type { ApiErrorBody } from '@/types/api'

type TokenProvider = () => string | null

interface RequestOptions extends Omit<RequestInit, 'body'> {
  body?: unknown
  auth?: boolean
}

const DEFAULT_BASE_URL = 'http://localhost:8080/dogan/api/v1'

class ApiClient {
  private baseUrl: string
  private tokenProvider: TokenProvider = () => null

  constructor(baseUrl = DEFAULT_BASE_URL) {
    this.baseUrl = baseUrl.replace(/\/$/, '')
  }

  setBaseUrl(baseUrl: string): void {
    this.baseUrl = baseUrl.replace(/\/$/, '')
  }

  setTokenProvider(provider: TokenProvider): void {
    this.tokenProvider = provider
  }

  async request<T>(path: string, options: RequestOptions = {}): Promise<T> {
    const { body, auth = true, headers, ...rest } = options

    const requestHeaders = new Headers(headers)
    requestHeaders.set('Accept', 'application/json')

    if (body !== undefined) {
      requestHeaders.set('Content-Type', 'application/json')
    }

    if (auth) {
      const token = this.tokenProvider()
      if (token) {
        requestHeaders.set('Authorization', `Bearer ${token}`)
      }
    }

    let response: Response

    try {
      response = await fetch(`${this.baseUrl}${path}`, {
        ...rest,
        headers: requestHeaders,
        body: body !== undefined ? JSON.stringify(body) : undefined,
      })
    } catch {
      throw new ApiError('Unable to reach the server. Check your connection or API URL.', 0)
    }

    if (response.status === 204) {
      return undefined as T
    }

    const contentType = response.headers.get('content-type') ?? ''
    const isJson = contentType.includes('application/json')
    const payload = isJson ? await response.json().catch(() => null) : await response.text()

    if (!response.ok) {
      const errorBody = payload as ApiErrorBody | null
      const serverError =
        errorBody && typeof errorBody === 'object' && 'error' in errorBody
          ? String((errorBody as { error?: string }).error ?? '')
          : ''
      const message =
        errorBody?.message ??
        (serverError.length > 0 ? serverError : undefined) ??
        (typeof payload === 'string' && payload.length > 0 ? payload : response.statusText) ??
        'Request failed.'

      throw new ApiError(message, response.status, payload)
    }

    return payload as T
  }

  get<T>(path: string, options?: Omit<RequestOptions, 'method' | 'body'>): Promise<T> {
    return this.request<T>(path, { ...options, method: 'GET' })
  }

  post<T>(
    path: string,
    body?: unknown,
    options?: Omit<RequestOptions, 'method' | 'body'>,
  ): Promise<T> {
    return this.request<T>(path, { ...options, method: 'POST', body })
  }

  patch<T>(
    path: string,
    body?: unknown,
    options?: Omit<RequestOptions, 'method' | 'body'>,
  ): Promise<T> {
    return this.request<T>(path, { ...options, method: 'PATCH', body })
  }

  delete<T>(path: string, options?: Omit<RequestOptions, 'method' | 'body'>): Promise<T> {
    return this.request<T>(path, { ...options, method: 'DELETE' })
  }

  /** Fetches a protected binary asset (e.g. gallery JPEG) for use in img src via blob URL. */
  async getBlobObjectUrl(path: string): Promise<string> {
    const token = this.tokenProvider()
    const headers = new Headers({ Accept: 'image/*' })
    if (token) {
      headers.set('Authorization', `Bearer ${token}`)
    }

    const response = await fetch(`${this.baseUrl}${path}`, { headers })
    if (!response.ok) {
      throw new ApiError(response.statusText || 'Failed to load image.', response.status)
    }

    const blob = await response.blob()
    // A 200 can still carry non-image bytes (JSON/HTML error page, zero-filled
    // file): as an <img> blob URL that renders as a broken image, so reject it
    // and let callers fall back instead.
    const contentType = response.headers.get('content-type') ?? blob.type
    if (!contentType.startsWith('image/') || blob.size === 0) {
      throw new ApiError('Server returned a non-image response.', response.status)
    }
    return URL.createObjectURL(blob)
  }
}

export const apiClient = new ApiClient()
