<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import NavSidebar from '@/components/NavSidebar.vue'
import AppFooter from '@/components/AppFooter.vue'
import { useSidebarCollapsed } from '@/composables/useSidebarCollapsed'

const props = withDefaults(
  defineProps<{
    title?: string
    subtitle?: string
    kicker?: string
    scrollable?: boolean
  }>(),
  { scrollable: true },
)

const route = useRoute()
const { collapsed, toggleCollapsed } = useSidebarCollapsed()

const mobileOpen = ref(false)
const clock = ref('--:--:--')
let clockTimer: ReturnType<typeof setInterval> | null = null

function tickClock(): void {
  clock.value = new Intl.DateTimeFormat('en-GB', {
    timeZone: 'Asia/Tehran',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  }).format(new Date())
}

onMounted(() => {
  tickClock()
  clockTimer = setInterval(tickClock, 1000)
})

onUnmounted(() => {
  if (clockTimer) {
    clearInterval(clockTimer)
    clockTimer = null
  }
})

watch(
  () => route.fullPath,
  () => {
    mobileOpen.value = false
  },
)

const kickerText = () =>
  props.kicker ??
  (typeof route.name === 'string' && route.name.length > 0 ? route.name : 'console')
</script>

<template>
  <div class="flex w-full" :class="scrollable ? 'min-h-screen' : 'h-screen overflow-hidden'">
    <NavSidebar
      :collapsed="collapsed"
      :mobile-open="mobileOpen"
      @toggle-collapse="toggleCollapsed"
      @close-mobile="mobileOpen = false"
    />
    <div v-if="mobileOpen" class="rail-backdrop" @click="mobileOpen = false" />

    <div class="flex min-h-0 min-w-0 flex-1 flex-col">
      <div class="mobile-bar">
        <button
          type="button"
          class="btn btn--ghost btn--icon"
          aria-label="Open navigation"
          @click="mobileOpen = true"
        >
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" aria-hidden="true">
            <path d="M4 6h16M4 12h16M4 18h16" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
          </svg>
        </button>
        <div class="flex min-w-0 items-center gap-2">
          <span class="rail-brand__wordmark">DOGAN</span>
          <span class="faint mono text-[0.5625rem] tracking-[0.18em] uppercase">/ field console</span>
        </div>
        <span class="ml-auto mono text-[0.625rem] text-[var(--muted)]">{{ kickerText() }}</span>
      </div>

      <div class="flex min-h-0 flex-1 flex-col">
        <header class="masthead" :class="{ 'masthead--compact': !scrollable }">
          <div class="min-w-0">
            <p class="kicker">
              <span class="dot dot--accent" aria-hidden="true" />
              {{ kickerText() }}
            </p>
            <h1 v-if="title" class="masthead__title">{{ title }}</h1>
            <p v-if="subtitle" class="masthead__subtitle">{{ subtitle }}</p>
          </div>
          <div class="masthead__side">
            <slot name="actions" />
            <span class="clock-chip" title="Local time in Tehran">
              <svg width="12" height="12" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                <circle cx="12" cy="12" r="9" stroke="currentColor" stroke-width="1.7" />
                <path d="M12 7v5l3 2" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
              </svg>
              <span>Tehran</span>
              <strong>{{ clock }}</strong>
            </span>
          </div>
        </header>

        <main
          class="reveal flex min-h-0 flex-1 flex-col"
          :class="
            scrollable
              ? 'overflow-auto px-5 py-5 sm:px-8 sm:py-6'
              : 'overflow-hidden px-4 py-3 sm:px-6 sm:py-4'
          "
        >
          <div class="min-h-0 flex-1" :class="{ 'flex flex-col': !scrollable }">
            <slot />
          </div>
        </main>

        <AppFooter v-if="scrollable" />
      </div>
    </div>
  </div>
</template>

<style scoped>
.mobile-bar {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  padding: 0.5rem 0.85rem;
  border-bottom: 1px solid var(--border);
  background: color-mix(in srgb, var(--bg-soft) 92%, transparent);
  backdrop-filter: blur(8px);
  position: sticky;
  top: 0;
  z-index: 40;
}

@media (min-width: 901px) {
  .mobile-bar {
    display: none;
  }
}

.masthead--compact {
  padding-block: 0.9rem;
}
</style>
