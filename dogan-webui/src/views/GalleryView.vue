<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppLayout from '@/components/AppLayout.vue'
import ErrorAlert from '@/components/ErrorAlert.vue'
import {
  deleteAllImages,
  deleteImage,
  fetchImageFullUrl,
  fetchImages,
  revokeGalleryObjectUrls,
} from '@/services/api/gallery'
import { getErrorMessage } from '@/services/api/errors'
import { formatTehranDateTime } from '@/utils/tehranTime'
import type { GalleryImage } from '@/types/api'

const PAGE_SIZE = 24

const route = useRoute()
const router = useRouter()

const images = ref<GalleryImage[]>([])
const loading = ref(true)
const errorMessage = ref<string | null>(null)
const lightboxImage = ref<GalleryImage | null>(null)
const lightboxFullUrl = ref<string | null>(null)
const lightboxLoading = ref(false)
const deleting = ref(false)
const flushing = ref(false)
const deletingSelection = ref(false)
const selectedIds = ref<string[]>([])
const successMessage = ref<string | null>(null)
const currentPage = ref(1)
const totalCaptures = ref(0)
const totalPages = ref(1)

const pageWindow = computed<(number | '…')[]>(() => {
  const wanted = new Set([1, totalPages.value, currentPage.value - 1, currentPage.value, currentPage.value + 1])
  const pages = [...wanted].filter((page) => page >= 1 && page <= totalPages.value).sort((a, b) => a - b)
  const windowed: (number | '…')[] = []
  for (const page of pages) {
    const previous = windowed[windowed.length - 1]
    if (typeof previous === 'number' && page - previous > 1) {
      windowed.push('…')
    }
    windowed.push(page)
  }
  return windowed
})

function revokeLightboxUrl(): void {
  if (lightboxFullUrl.value?.startsWith('blob:')) {
    URL.revokeObjectURL(lightboxFullUrl.value)
  }
  lightboxFullUrl.value = null
}

async function openLightbox(image: GalleryImage): Promise<void> {
  closeLightbox()
  lightboxImage.value = image
  lightboxLoading.value = true
  try {
    lightboxFullUrl.value = await fetchImageFullUrl(image.id)
  } catch (error) {
    errorMessage.value = getErrorMessage(error, 'Unable to load full image.')
    closeLightbox()
  } finally {
    lightboxLoading.value = false
  }
}

function closeLightbox(): void {
  revokeLightboxUrl()
  lightboxImage.value = null
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') {
    closeLightbox()
  }
}

async function loadPage(page: number): Promise<void> {
  loading.value = true
  errorMessage.value = null
  successMessage.value = null
  try {
    const result = await fetchImages(page, PAGE_SIZE)
    revokeGalleryObjectUrls(images.value)
    images.value = result.images
    totalCaptures.value = result.total
    totalPages.value = Math.max(1, result.totalPages)
    currentPage.value = result.page
    if (totalCaptures.value > 0 && page > totalPages.value) {
      // The requested page shrank away (e.g. retention purge): land on the last page.
      await loadPage(totalPages.value)
    }
  } catch (error) {
    errorMessage.value = getErrorMessage(error, 'Unable to load gallery images.')
  } finally {
    loading.value = false
  }
}

async function goToPage(page: number): Promise<void> {
  const target = Math.min(Math.max(1, page), totalPages.value)
  if (target === currentPage.value || loading.value) {
    return
  }
  closeLightbox()
  await loadPage(target)
  await router.replace({ query: target > 1 ? { page: String(target) } : {} })
  window.scrollTo({ top: 0 })
}

function isSelected(imageId: string): boolean {
  return selectedIds.value.includes(imageId)
}

function toggleSelected(imageId: string): void {
  selectedIds.value = isSelected(imageId)
    ? selectedIds.value.filter((id) => id !== imageId)
    : [...selectedIds.value, imageId]
}

async function deleteSelectedImages(): Promise<void> {
  const ids = [...selectedIds.value]
  if (ids.length === 0 || deletingSelection.value || flushing.value || deleting.value) {
    return
  }
  if (!window.confirm(`Delete ${ids.length} selected captures? This cannot be undone.`)) {
    return
  }
  deletingSelection.value = true
  errorMessage.value = null
  closeLightbox()
  try {
    const results = await Promise.allSettled(ids.map((id) => deleteImage(id)))
    selectedIds.value = ids.filter((_, index) => results[index].status === 'rejected')
    await loadPage(currentPage.value)
    const page = Math.min(currentPage.value, totalPages.value)
    await router.replace({ query: page > 1 ? { page: String(page) } : {} })
    const deletedCount = ids.length - selectedIds.value.length
    if (selectedIds.value.length === 0) {
      successMessage.value = `Deleted ${deletedCount} captures.`
    } else if (deletedCount === 0) {
      errorMessage.value = 'Unable to delete the selected captures.'
    } else {
      successMessage.value = `Deleted ${deletedCount} of ${ids.length} captures.`
    }
  } finally {
    deletingSelection.value = false
  }
}

async function flushAllImages(): Promise<void> {
  if (flushing.value || deleting.value || deletingSelection.value || totalCaptures.value === 0) {
    return
  }
  if (!window.confirm(`Delete all ${totalCaptures.value} captures? This cannot be undone.`)) {
    return
  }
  flushing.value = true
  errorMessage.value = null
  closeLightbox()
  try {
    const deleted = await deleteAllImages()
    selectedIds.value = []
    await loadPage(1)
    await router.replace({ query: {} })
    successMessage.value = `Deleted ${deleted} captures.`
  } catch (error) {
    errorMessage.value = getErrorMessage(error, 'Unable to delete captures.')
  } finally {
    flushing.value = false
  }
}

async function deleteLightboxImage(): Promise<void> {
  const image = lightboxImage.value
  if (!image || deleting.value || flushing.value || deletingSelection.value) {
    return
  }
  if (!window.confirm('Delete this capture? This cannot be undone.')) {
    return
  }
  deleting.value = true
  errorMessage.value = null
  closeLightbox()
  try {
    await deleteImage(image.id)
    selectedIds.value = selectedIds.value.filter((id) => id !== image.id)
    await loadPage(currentPage.value)
    const page = Math.min(currentPage.value, totalPages.value)
    await router.replace({ query: page > 1 ? { page: String(page) } : {} })
    successMessage.value = 'Capture deleted.'
  } catch (error) {
    errorMessage.value = getErrorMessage(error, 'Unable to delete this capture.')
  } finally {
    deleting.value = false
  }
}

onMounted(() => {
  window.addEventListener('keydown', onKeydown)
  const requested = Number.parseInt(String(route.query.page ?? ''), 10)
  void loadPage(Number.isFinite(requested) && requested > 0 ? requested : 1)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  revokeGalleryObjectUrls(images.value)
  closeLightbox()
})
</script>

<template>
  <AppLayout
    title="Gallery"
    kicker="operations / 03"
    subtitle="Captures from today. Older photos are removed automatically."
  >
    <template #actions>
      <span class="pill">
        <span class="dot dot--accent" aria-hidden="true" />
        {{ totalCaptures }} captures
      </span>
      <template v-if="selectedIds.length > 0">
        <span class="pill pill--accent">{{ selectedIds.length }} selected</span>
        <button
          type="button"
          class="btn btn--danger btn--sm"
          :disabled="deletingSelection || flushing || deleting"
          @click="deleteSelectedImages"
        >
          {{ deletingSelection ? 'Deleting…' : `Delete selected (${selectedIds.length})` }}
        </button>
        <button
          type="button"
          class="btn btn--ghost btn--sm"
          :disabled="deletingSelection"
          @click="selectedIds = []"
        >
          Clear
        </button>
      </template>
      <button
        type="button"
        class="btn btn--danger btn--sm"
        :disabled="loading || deleting || flushing || deletingSelection || totalCaptures === 0"
        @click="flushAllImages"
      >
        {{ flushing ? 'Flushing…' : 'Flush all' }}
      </button>
    </template>

    <div class="page-stack">
      <ErrorAlert v-if="errorMessage" title="Gallery unavailable" :message="errorMessage" />
      <div v-if="successMessage" class="alert alert--success" role="status">
        <p>{{ successMessage }}</p>
      </div>

      <div v-if="loading" class="loading-line">
        <span class="dot dot--accent" aria-hidden="true" />
        Loading captures…
      </div>

      <div v-else-if="images.length === 0" class="empty">
        <span class="empty__mark" aria-hidden="true">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none">
            <rect x="3" y="5" width="18" height="14" rx="2" stroke="currentColor" stroke-width="1.7" />
            <circle cx="8.5" cy="10" r="1.5" fill="currentColor" />
            <path d="M21 16l-5-5L8 19" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
          </svg>
        </span>
        <p class="font-medium text-[var(--text)]">No captures today</p>
        <p class="max-w-[42ch]">Photos from your device appear here as they arrive.</p>
      </div>

      <div v-else class="gallery-grid">
        <div v-for="image in images" :key="image.id" class="gallery-tile-wrap">
        <button
          type="button"
          class="gallery-tile"
          :class="{ 'gallery-tile--selected': isSelected(image.id) }"
          :title="`${image.caption ?? 'Untitled capture'} — ${formatTehranDateTime(image.capturedAt)}`"
          :aria-label="`Open ${image.caption ?? 'captured image'} captured ${formatTehranDateTime(image.capturedAt)}`"
          @click="openLightbox(image)"
        >
          <img
            :src="image.thumbnailUrl ?? image.url"
            :alt="image.caption ?? 'Captured image'"
            loading="lazy"
          />
          <span class="gallery-tile__meta">
            <span>{{ formatTehranDateTime(image.capturedAt).split(' ')[1] ?? '' }}</span>
            <span class="text-white/55">{{ image.caption || 'Frame' }}</span>
          </span>
        </button>
        <button
          type="button"
          class="gallery-tile__select"
          :aria-pressed="isSelected(image.id)"
          :aria-label="`${isSelected(image.id) ? 'Deselect' : 'Select'} capture from ${formatTehranDateTime(image.capturedAt)}`"
          @click.stop="toggleSelected(image.id)"
        >
          <svg v-if="isSelected(image.id)" class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
            <path d="M5 12.5l4.5 4.5L19 7.5" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
        </button>
        </div>
      </div>

      <nav v-if="!loading && totalPages > 1" class="gallery-pagination" aria-label="Gallery pages">
        <button
          type="button"
          class="btn btn--ghost btn--sm"
          aria-label="Previous page"
          :disabled="currentPage <= 1"
          @click="goToPage(currentPage - 1)"
        >
          ← Prev
        </button>
        <template v-for="(item, index) in pageWindow" :key="index">
          <span v-if="item === '…'" class="gallery-pagination__ellipsis" aria-hidden="true">…</span>
          <button
            v-else
            type="button"
            class="btn btn--sm gallery-pagination__page"
            :class="item === currentPage ? 'btn--primary' : 'btn--ghost'"
            :aria-current="item === currentPage ? 'page' : undefined"
            :aria-label="`Page ${item}`"
            @click="goToPage(item)"
          >
            {{ item }}
          </button>
        </template>
        <button
          type="button"
          class="btn btn--ghost btn--sm"
          aria-label="Next page"
          :disabled="currentPage >= totalPages"
          @click="goToPage(currentPage + 1)"
        >
          Next →
        </button>
        <span class="gallery-pagination__status">Page {{ currentPage }} of {{ totalPages }}</span>
      </nav>
    </div>

    <div v-if="lightboxImage" class="lightbox" role="dialog" aria-modal="true" aria-label="Image preview" @click.self="closeLightbox">
      <div class="lightbox__panel reveal">
        <div class="lightbox__bar">
          <div class="flex min-w-0 items-center gap-3">
            <span class="panel-label">Capture</span>
            <span class="mono truncate text-[0.6875rem] text-[var(--muted)]">
              {{ formatTehranDateTime(lightboxImage.capturedAt) }}
            </span>
          </div>
          <div class="flex items-center gap-2">
            <button
              type="button"
              class="btn btn--danger btn--sm cursor-pointer"
              :disabled="deleting || flushing || deletingSelection"
              @click="deleteLightboxImage"
            >
              <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                <path d="M4 7h16M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2m3 0-1 13a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1L6 7" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
              </svg>
              {{ deleting ? 'Deleting…' : 'Delete' }}
            </button>
          <button type="button" class="btn btn--ghost btn--sm cursor-pointer" @click="closeLightbox">
            <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
              <path d="M6 6l12 12M18 6L6 18" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
            </svg>
            Close
          </button>
          </div>
        </div>
        <div class="lightbox__body">
          <div v-if="lightboxLoading" class="loading-line">Loading full image…</div>
          <img
            v-else-if="lightboxFullUrl"
            :src="lightboxFullUrl"
            :alt="lightboxImage.caption ?? 'Captured image'"
            class="lightbox__image"
          />
        </div>
      </div>
    </div>
  </AppLayout>
</template>
