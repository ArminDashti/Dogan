import { apiClient } from './client'
import type { GalleryImage, GalleryImagesPage } from '@/types/api'

interface GalleryImageWire {
  id: string
  url: string
  thumbnail_url?: string
  caption?: string
  captured_at: string
  device_id?: string
}

function mapMetadata(image: GalleryImageWire): GalleryImage {
  return {
    id: image.id,
    url: image.url,
    thumbnailUrl: image.thumbnail_url ?? image.url,
    caption: image.caption,
    capturedAt: image.captured_at,
    deviceId: image.device_id,
  }
}

interface GalleryImagesPageWire {
  images?: GalleryImageWire[]
  total?: number
  page?: number
  page_size?: number
  total_pages?: number
}

export async function fetchImages(page = 1, pageSize = 24): Promise<GalleryImagesPage> {
  const raw = await apiClient.get<GalleryImagesPageWire | GalleryImageWire[]>(
    `/images?page=${page}&pageSize=${pageSize}`,
  )
  // Older APIs ignore the query and return the full array; slice it here so
  // the gallery still pages (and only fetches one page of thumbnails).
  const wire: GalleryImagesPageWire = Array.isArray(raw)
    ? {
        images: raw.slice((page - 1) * pageSize, page * pageSize),
        total: raw.length,
        page,
        page_size: pageSize,
        total_pages: Math.ceil(raw.length / pageSize),
      }
    : raw
  const items = (wire.images ?? []).map(mapMetadata)
  const withThumbs = await Promise.all(
    items.map(async (image) => {
      try {
        const thumbnailUrl = await apiClient.getBlobObjectUrl(`/images/${image.id}/thumbnail`)
        return { ...image, thumbnailUrl }
      } catch {
        return image
      }
    }),
  )
  return {
    images: withThumbs,
    total: wire.total ?? withThumbs.length,
    page: wire.page ?? page,
    pageSize: wire.page_size ?? pageSize,
    totalPages: wire.total_pages ?? 1,
  }
}

export async function fetchImageFullUrl(imageId: string): Promise<string> {
  return apiClient.getBlobObjectUrl(`/images/${imageId}`)
}

export async function deleteImage(imageId: string): Promise<void> {
  await apiClient.delete<void>(`/images/${imageId}`)
}

/** Flushes the whole gallery server-side; resolves with how many rows were deleted. */
export async function deleteAllImages(): Promise<number> {
  const result = await apiClient.delete<{ deleted?: number }>('/images')
  return result.deleted ?? 0
}

/** Metadata only (no blob downloads) — cheap enough to poll for a new capture id. */
export async function fetchLatestDeviceImageMeta(
  deviceId: string,
): Promise<GalleryImage | null> {
  try {
    const image = await apiClient.get<GalleryImageWire>(`/devices/${deviceId}/last-image`)
    return mapMetadata(image)
  } catch {
    return null
  }
}

/** Downloads thumbnail + full image blobs for a metadata item and swaps in blob URLs. */
export async function fetchDeviceImageUrls(image: GalleryImage): Promise<GalleryImage> {
  const [thumbnailUrl, url] = await Promise.all([
    apiClient.getBlobObjectUrl(`/images/${image.id}/thumbnail`),
    apiClient.getBlobObjectUrl(`/images/${image.id}`),
  ])
  return { ...image, thumbnailUrl, url }
}

export function revokeGalleryObjectUrls(images: GalleryImage[]): void {
  for (const image of images) {
    if (image.url.startsWith('blob:')) {
      URL.revokeObjectURL(image.url)
    }
    const thumb = image.thumbnailUrl
    if (thumb && thumb.startsWith('blob:') && thumb !== image.url) {
      URL.revokeObjectURL(thumb)
    }
  }
}