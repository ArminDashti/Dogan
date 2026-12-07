<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import AppLayout from '@/components/AppLayout.vue'
import ErrorAlert from '@/components/ErrorAlert.vue'
import { fetchImageFullUrl, fetchImages, revokeGalleryObjectUrls } from '@/services/api/gallery'
import { getErrorMessage } from '@/services/api/errors'
import { formatTehranDateTime } from '@/utils/tehranTime'
import type { GalleryImage } from '@/types/api'

const images = ref<GalleryImage[]>([])
const loading = ref(true)
const errorMessage = ref<string | null>(null)
const lightboxImage = ref<GalleryImage | null>(null)
const lightboxFullUrl = ref<string | null>(null)
const lightboxLoading = ref(false)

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

onMounted(async () => {
  loading.value = true
  errorMessage.value = null
  window.addEventListener('keydown', onKeydown)

  try {
    images.value = await fetchImages()
  } catch (error) {
    errorMessage.value = getErrorMessage(error, 'Unable to load gallery images.')
  } finally {
    loading.value = false
  }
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
        {{ images.length }} captures
      </span>
    </template>

    <div class="page-stack">
      <ErrorAlert v-if="errorMessage" title="Gallery unavailable" :message="errorMessage" />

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
        <button
          v-for="image in images"
          :key="image.id"
          type="button"
          class="gallery-tile"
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
      </div>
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
          <button type="button" class="btn btn--ghost btn--sm cursor-pointer" @click="closeLightbox">
            <svg class="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
              <path d="M6 6l12 12M18 6L6 18" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
            </svg>
            Close
          </button>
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
