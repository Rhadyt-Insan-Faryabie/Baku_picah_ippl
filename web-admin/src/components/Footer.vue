<script setup>
const currentYear = new Date().getFullYear();
</script>

<template>
  <footer class="bp-footer flex flex-col sm:flex-row items-center justify-between gap-3 px-6 py-4 text-xs">
    <div class="flex items-center gap-3">
      <img src="/logo-bakupicah.svg" alt="Logo BAKU PICAH" class="w-6 h-6 rounded" />
      <span class="font-semibold tracking-wide text-neutral-200">
        BAKU PICAH Control Room
      </span>
      <span class="text-neutral-500">·</span>
      <span class="text-neutral-400">
        &copy; {{ currentYear }} Sistem Matchmaking MMA
      </span>
    </div>

    <div class="flex flex-wrap items-center gap-4 text-neutral-400">
      <span class="flex items-center gap-1.5">
        <i class="fa-solid fa-shield-halved text-red-500"></i>
        Escrow &amp; Verifikasi Aktif
      </span>
      <span class="flex items-center gap-1.5">
        <i class="fa-solid fa-circle-check text-emerald-500"></i>
        Vue 3 + Tailwind
      </span>
    </div>
  </footer>
</template>

<style scoped>
.bp-footer {
  border-top: 1px solid var(--border);
  background: rgba(18, 18, 18, 0.9);
  color: var(--text-muted);
}
</style>
