<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ErrorAlert from '@/components/ErrorAlert.vue'
import { useAuthStore } from '@/stores/auth'
import { getErrorMessage } from '@/services/api/errors'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const email = ref('')
const password = ref('')
const errorMessage = ref<string | null>(null)

const redirectPath = computed(() => {
  const redirect = route.query.redirect
  return typeof redirect === 'string' && redirect.startsWith('/') ? redirect : '/device'
})

async function handleSubmit(): Promise<void> {
  errorMessage.value = null

  if (!email.value || !password.value) {
    errorMessage.value = 'Enter your username and password.'
    return
  }

  try {
    await authStore.login(email.value.trim(), password.value)
    await router.replace(redirectPath.value)
  } catch (error) {
    errorMessage.value = getErrorMessage(error, 'Unable to sign in.')
  }
}
</script>

<template>
  <div class="login">
    <section class="login__brand">
      <div class="flex flex-col gap-10">
        <div class="rail-brand">
          <span class="rail-brand__mark" aria-hidden="true">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none">
              <circle cx="12" cy="12" r="7.2" stroke="currentColor" stroke-width="1.6" />
              <circle cx="12" cy="12" r="2.6" stroke="currentColor" stroke-width="1.6" />
              <path
                d="M12 2.2v3M12 18.8v3M2.2 12h3M18.8 12h3"
                stroke="currentColor"
                stroke-width="1.6"
                stroke-linecap="round"
              />
            </svg>
          </span>
          <div class="rail-brand__text">
            <p class="rail-brand__wordmark">Dogan</p>
            <p class="rail-brand__sub">Field console</p>
          </div>
        </div>

        <div>
          <p class="kicker">
            <span class="dot dot--accent" aria-hidden="true" />
            Remote operations
          </p>
          <h1 class="login__display mt-4">
            Field visibility,<br />
            one console.
          </h1>
          <p class="login__quote">
            Live camera, telemetry, captures and session audit for every Dogan edge device on the
            network.
          </p>
        </div>

        <div class="hazard-rule" />
      </div>

      <dl class="login__spec">
        <div>
          <dt>Sections</dt>
          <dd>06</dd>
        </div>
        <div>
          <dt>Protocol</dt>
          <dd>WHEP · HLS</dd>
        </div>
        <div>
          <dt>Region</dt>
          <dd>TEHRAN</dd>
        </div>
      </dl>
    </section>

    <section class="login__form-side">
      <div class="login__panel reveal">
        <div class="mb-7 flex items-center gap-2.5 sm:hidden">
          <span class="rail-brand__mark" aria-hidden="true">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
              <circle cx="12" cy="12" r="7.2" stroke="currentColor" stroke-width="1.6" />
              <circle cx="12" cy="12" r="2.6" stroke="currentColor" stroke-width="1.6" />
            </svg>
          </span>
          <span class="rail-brand__wordmark">Dogan</span>
        </div>

        <p class="kicker">Access</p>
        <h2 class="mt-2 text-[1.65rem] font-semibold leading-tight tracking-[-0.02em] text-[var(--text)]">
          Operator sign-in
        </h2>
        <p class="mt-1.5 text-sm text-[var(--muted)]">
          Authenticate to reach devices, streams and telemetry.
        </p>

        <form class="mt-7 space-y-4" @submit.prevent="handleSubmit">
          <ErrorAlert v-if="errorMessage" title="Sign in failed" :message="errorMessage" />

          <label class="field">
            <span class="field-label">Email or username</span>
            <input
              v-model="email"
              type="text"
              autocomplete="username"
              required
              class="input"
              placeholder="admin@dogan.local"
            />
          </label>

          <label class="field">
            <span class="field-label">Password</span>
            <input
              v-model="password"
              type="password"
              autocomplete="current-password"
              required
              class="input"
              placeholder="••••••••"
            />
          </label>

          <button
            type="submit"
            class="btn btn--primary w-full cursor-pointer"
            :disabled="authStore.loading"
          >
            <svg class="h-4 w-4" viewBox="0 0 24 24" fill="none" aria-hidden="true">
              <path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4" stroke="currentColor" stroke-width="1.8" />
              <path d="M10 17l5-5-5-5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
              <path d="M15 12H3" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
            </svg>
            {{ authStore.loading ? 'Signing in…' : 'Enter console' }}
          </button>
        </form>

        <div class="mt-7 flex items-center gap-2 border-t border-[var(--border)] pt-4">
          <span class="dot dot--live" aria-hidden="true" />
          <p class="font-mono text-[0.5625rem] uppercase tracking-[0.14em] text-[var(--faint)]">
            Session secured · token stored on this device
          </p>
        </div>
      </div>
    </section>
  </div>
</template>
