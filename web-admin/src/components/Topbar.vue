<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue';
import { useRouter } from 'vue-router';
import Modal from './Modal.vue';
import api from '../services/api';
import { escrows as escrowSeed } from '../services/mockData';

defineProps({
  title: { type: String, default: '' },
});
defineEmits(['toggle-sidebar', 'logout']);

const router = useRouter();
const searchQuery = ref('');
const currentTime = ref('');

const showDateModal = ref(false);
const loadingTx = ref(false);
const transactions = ref([]);

const showNotifModal = ref(false);
const loadingNotif = ref(false);
const notifications = ref([]);
const hasUnreadNotif = ref(true);

const showAdminModal = ref(false);
const adminProfile = computed(() => {
  try {
    return JSON.parse(localStorage.getItem('bp_admin_user') || '{}');
  } catch (e) {
    return {};
  }
});
const apiBaseUrl = api.defaults.baseURL || 'http://localhost:8000/api';

// Ambil bout & laporan terbaru dari API Railway saat tombol lonceng notifikasi diklik
async function loadNotifications() {
  loadingNotif.value = true;
  const items = [];
  try {
    const [boutsRes, reportsRes] = await Promise.allSettled([
      api.get('/bout/'),
      api.get('/reports/'),
    ]);

    if (boutsRes.status === 'fulfilled' && Array.isArray(boutsRes.value.data)) {
      boutsRes.value.data
        .filter((b) => String(b.status || '').toLowerCase() === 'awaiting_admin')
        .forEach((b) => {
          items.push({
            id: `bout-${b.id}`,
            title: `Bout #${b.id} menunggu verifikasi admin`,
            desc: `${b.location || 'Arena Netral'} · Kedua deposit lunas`,
            routeName: 'bouts',
            tone: 'warning',
          });
        });
    }

    if (reportsRes.status === 'fulfilled' && Array.isArray(reportsRes.value.data)) {
      reportsRes.value.data
        .filter((r) => String(r.status || '').toLowerCase() === 'pending')
        .forEach((r) => {
          items.push({
            id: `report-${r.id}`,
            title: `Laporan baru: ${r.reason || 'Pelanggaran'}`,
            desc: `Severity: ${r.severity || 'Medium'} · Perlu ditinjau`,
            routeName: 'moderation',
            tone: 'danger',
          });
        });
    }
  } finally {
    notifications.value = items;
    loadingNotif.value = false;
  }
}

function openNotifModal() {
  showNotifModal.value = true;
  hasUnreadNotif.value = false;
  loadNotifications();
}

function openNotifRoute(routeName) {
  showNotifModal.value = false;
  router.push({ name: routeName });
}

function getTodayIsoDate() {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

const selectedDate = ref(getTodayIsoDate());

function toLocalDateKey(value) {
  if (!value) return '';
  const dt = new Date(value);
  if (Number.isNaN(dt.getTime())) return String(value).slice(0, 10);
  const y = dt.getFullYear();
  const m = String(dt.getMonth() + 1).padStart(2, '0');
  const d = String(dt.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

const transactionsOnDate = computed(() =>
  transactions.value.filter((item) => toLocalDateKey(item.date) === selectedDate.value),
);

// Tombol Kalender: buka popup filter transaksi escrow berdasarkan tanggal
async function openDateModal() {
  showDateModal.value = true;
  loadingTx.value = true;
  try {
    const res = await api.get('/payment/escrow-ledger');
    transactions.value = Array.isArray(res.data) ? res.data : [];
  } catch (e) {
    transactions.value = [...escrowSeed];
  } finally {
    loadingTx.value = false;
  }
}

function goToEscrow() {
  showDateModal.value = false;
  router.push({ name: 'escrow' });
}

// Kotak Pencarian Global (Enter): arahkan ke halaman sesuai kata kunci (bt-, esc-, ds-, dll)
function handleGlobalSearch() {
  const q = searchQuery.value.trim().toLowerCase();
  if (!q) return;
  if (q.startsWith('bt-') || q.includes('bout') || q.includes('laga')) {
    router.push({ name: 'bouts' });
  } else if (q.startsWith('esc-') || q.includes('escrow') || q.includes('deposit') || q.includes('rp')) {
    router.push({ name: 'escrow' });
  } else if (q.startsWith('ds-') || q.includes('sengketa') || q.includes('arbitrase')) {
    router.push({ name: 'arbitration' });
  } else if (q.includes('lapor') || q.includes('moderasi')) {
    router.push({ name: 'moderation' });
  } else if (q.includes('gym') || q.includes('kelas') || q.includes('master')) {
    router.push({ name: 'master-data' });
  } else {
    router.push({ name: 'fighters' });
  }
}

// Jam live di navbar atas (diperbarui otomatis setiap 30 detik)
function updateClock() {
  const now = new Date();
  const options = {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    timeZoneName: 'short',
  };
  try {
    currentTime.value = now.toLocaleDateString('id-ID', options);
  } catch (e) {
    currentTime.value = '16 Oktober 2026 · 14:32 WIB';
  }
}

let timer = null;
onMounted(() => {
  updateClock();
  timer = setInterval(updateClock, 30000);
});

onUnmounted(() => {
  if (timer) clearInterval(timer);
});
</script>

<template>
  <header class="topbar">
    <div class="topbar__left">
      <!-- Tombol Hamburger (≡): memicu toggleSidebar di AdminLayout.vue (responsif HP & desktop) -->
      <button class="topbar__hamburger btn-icon" @click="$emit('toggle-sidebar')">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <line x1="3" y1="12" x2="21" y2="12"></line>
          <line x1="3" y1="6" x2="21" y2="6"></line>
          <line x1="3" y1="18" x2="21" y2="18"></line>
        </svg>
      </button>

      <!-- Global Search Bar (Figma 3:1294) -->
      <div class="search-box">
        <svg class="search-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <circle cx="11" cy="11" r="8"></circle>
          <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
        </svg>
        <input
          v-model="searchQuery"
          type="text"
          class="search-input"
          placeholder="Cari fighter, ID bout, atau transaksi…"
          @keyup.enter="handleGlobalSearch"
        />
      </div>
    </div>

    <div class="topbar__right">
      <!-- Live Date & Clock Pill (Clickable Date Transaction Inspector) -->
      <button
        type="button"
        class="date-pill"
        title="Klik untuk pilih tanggal & lihat transaksi"
        @click="openDateModal"
      >
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
          <rect x="3" y="4" width="18" height="18" rx="2" ry="2"></rect>
          <line x1="16" y1="2" x2="16" y2="6"></line>
          <line x1="8" y1="2" x2="8" y2="6"></line>
          <line x1="3" y1="10" x2="21" y2="10"></line>
        </svg>
        <span>{{ currentTime || '16 Oktober 2026 · 14:32 WIB' }}</span>
      </button>

      <!-- Admin Status Pill -->
      <button
        type="button"
        class="admin-badge"
        title="Lihat profil & status sesi admin"
        @click="showAdminModal = true"
      >
        <span class="admin-badge__dot"></span>
        <span>ADMIN</span>
      </button>

      <!-- Notifications Bell -->
      <button type="button" class="btn-icon" title="Notifikasi Baru" @click="openNotifModal">
        <div class="bell-wrapper">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"></path>
            <path d="M13.73 21a2 2 0 0 1-3.46 0"></path>
          </svg>
          <span v-if="hasUnreadNotif" class="notification-badge"></span>
        </div>
      </button>

      <!-- Logout Button -->
      <button class="btn-logout-top" @click="$emit('logout')">
        Keluar
      </button>
    </div>

    <Modal
      :open="showDateModal"
      title="Transaksi Berdasarkan Tanggal"
      @close="showDateModal = false"
    >
    <div class="date-modal">
      <div class="date-modal__controls">
        <label class="date-modal__label" for="topbar-date-picker">Pilih Tanggal</label>
        <div class="date-modal__input-row">
          <input
            id="topbar-date-picker"
            v-model="selectedDate"
            type="date"
            class="date-modal__input"
          />
          <button
            type="button"
            class="btn btn--ghost date-modal__today"
            @click="selectedDate = getTodayIsoDate()"
          >
            Hari Ini
          </button>
        </div>
      </div>

      <p class="date-modal__summary">
        <span v-if="loadingTx">Memuat transaksi...</span>
        <span v-else>
          Ditemukan <strong>{{ transactionsOnDate.length }}</strong> transaksi pada <strong>{{ selectedDate }}</strong>
        </span>
      </p>

      <div v-if="!loadingTx && transactionsOnDate.length === 0" class="date-modal__empty">
        Tidak ada transaksi deposit/escrow pada tanggal ini.
      </div>

      <div v-else class="date-modal__list">
        <div v-for="tx in transactionsOnDate" :key="tx.id" class="date-modal__item">
          <div class="date-modal__item-top">
            <span class="date-modal__id">{{ tx.id }} · {{ tx.boutId }}</span>
            <span class="date-modal__amount">{{ tx.amount }}</span>
          </div>
          <div class="date-modal__fighter">{{ tx.fighterName }}</div>
          <div class="date-modal__meta">
            <span>{{ tx.method }}</span>
            <span>{{ tx.status }}</span>
          </div>
        </div>
      </div>
    </div>

    <template #footer>
      <button type="button" class="btn btn--ghost" @click="showDateModal = false">Tutup</button>
      <button type="button" class="btn btn--primary" @click="goToEscrow">Buka Escrow Ledger</button>
    </template>
  </Modal>

  <Modal
    :open="showNotifModal"
    title="Notifikasi Operasional"
    @close="showNotifModal = false"
  >
    <div class="date-modal">
      <p class="date-modal__summary">
        <span v-if="loadingNotif">Memeriksa antrean verifikasi &amp; laporan...</span>
        <span v-else>
          Ada <strong>{{ notifications.length }}</strong> item yang perlu perhatian admin
        </span>
      </p>

      <div v-if="!loadingNotif && notifications.length === 0" class="date-modal__empty">
        Semua aman! Tidak ada bout menunggu verifikasi atau laporan pending saat ini.
      </div>

      <div v-else class="date-modal__list">
        <button
          v-for="n in notifications"
          :key="n.id"
          type="button"
          class="date-modal__item notif-item"
          @click="openNotifRoute(n.routeName)"
        >
          <div class="date-modal__item-top">
            <span class="date-modal__fighter">{{ n.title }}</span>
            <span class="notif-link">Buka →</span>
          </div>
          <div class="date-modal__meta">
            <span>{{ n.desc }}</span>
          </div>
        </button>
      </div>
    </div>

    <template #footer>
      <button type="button" class="btn btn--ghost" @click="showNotifModal = false">Tutup</button>
    </template>
  </Modal>

  <Modal
    :open="showAdminModal"
    title="Profil &amp; Sesi Administrator"
    @close="showAdminModal = false"
  >
    <div class="date-modal">
      <div class="date-modal__item">
        <div class="date-modal__item-top">
          <span class="date-modal__id">Nama Admin</span>
          <span class="date-modal__fighter">{{ adminProfile.full_name || adminProfile.name || 'Administrator' }}</span>
        </div>
      </div>
      <div class="date-modal__item">
        <div class="date-modal__item-top">
          <span class="date-modal__id">Email</span>
          <span class="date-modal__fighter">{{ adminProfile.email || 'admin@bakupicah.id' }}</span>
        </div>
      </div>
      <div class="date-modal__item">
        <div class="date-modal__item-top">
          <span class="date-modal__id">Role &amp; Sesi</span>
          <span class="date-modal__amount">{{ (adminProfile.role || 'admin').toUpperCase() }} · AKTIF</span>
        </div>
      </div>
      <div class="date-modal__item">
        <div class="date-modal__item-top">
          <span class="date-modal__id">Backend API</span>
          <span class="date-modal__meta">{{ apiBaseUrl }}</span>
        </div>
      </div>
    </div>

    <template #footer>
      <button type="button" class="btn btn--ghost" @click="showAdminModal = false">Tutup</button>
      <button type="button" class="btn btn--primary" @click="showAdminModal = false; $emit('logout')">Keluar Sesi</button>
    </template>
  </Modal>
  </header>
</template>

<style scoped>
.topbar {
  height: 64px;
  background: #181818;
  border-bottom: 1px solid #2c2c2c;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 0 24px;
  position: sticky;
  top: 0;
  z-index: 40;
}

.topbar__left {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 1;
  max-width: 520px;
}

.topbar__hamburger {
  display: none;
}

.btn-icon {
  background: transparent;
  border: none;
  color: #a0a0a0;
  padding: 8px;
  border-radius: 8px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.15s ease;
}

.btn-icon:hover {
  background: #262626;
  color: #ffffff;
}

.search-box {
  display: flex;
  align-items: center;
  background: #121212;
  border: 1px solid #2c2c2c;
  border-radius: 8px;
  padding: 0 12px;
  height: 38px;
  width: 100%;
  max-width: 380px;
  transition: border-color 0.15s ease;
}

.search-box:focus-within {
  border-color: #b30000;
  box-shadow: 0 0 0 2px rgba(179, 0, 0, 0.2);
}

.search-icon {
  color: #666666;
  margin-right: 8px;
  flex-shrink: 0;
}

.search-input {
  background: transparent;
  border: none;
  outline: none;
  color: #f5f5f5;
  font-size: 13px;
  width: 100%;
}

.search-input::placeholder {
  color: #707070;
}

.topbar__right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.date-pill {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #999999;
  background: #1e1e1e;
  padding: 6px 12px;
  border-radius: 6px;
  border: 1px solid #2b2b2b;
  cursor: pointer;
  transition: all 0.15s ease;
}

.date-pill:hover {
  color: #f5f5f5;
  border-color: #4a4a4a;
  background: #252525;
}

.date-modal {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.date-modal__controls {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.date-modal__label {
  font-size: 12px;
  font-weight: 600;
  color: #b5b5b5;
}

.date-modal__input-row {
  display: flex;
  gap: 8px;
  align-items: center;
}

.date-modal__input {
  flex: 1;
  background: #141414;
  border: 1px solid #333333;
  color: #f5f5f5;
  color-scheme: dark;
  border-radius: 6px;
  padding: 8px 10px;
  font-size: 13px;
}

.date-modal__input::-webkit-calendar-picker-indicator {
  opacity: 0.9;
  cursor: pointer;
}

.date-modal__today {
  padding: 8px 12px;
  font-size: 12px;
}

.date-modal__summary {
  margin: 0;
  font-size: 12.5px;
  color: #b5b5b5;
}

.date-modal__empty {
  padding: 20px;
  text-align: center;
  font-size: 13px;
  color: #888888;
  background: #141414;
  border: 1px dashed #303030;
  border-radius: 8px;
}

.date-modal__list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 280px;
  overflow-y: auto;
}

.date-modal__item {
  background: #141414;
  border: 1px solid #2c2c2c;
  border-radius: 8px;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.date-modal__item-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 12px;
}

.date-modal__id {
  color: #a0a0a0;
  font-weight: 600;
}

.date-modal__amount {
  color: #4ade80;
  font-weight: 700;
}

.date-modal__fighter {
  color: #f5f5f5;
  font-size: 13.5px;
  font-weight: 600;
}

.date-modal__meta {
  display: flex;
  justify-content: space-between;
  font-size: 11.5px;
  color: #8a8a8a;
}

.notif-item {
  width: 100%;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.notif-item:hover {
  border-color: #8a0303;
  background: #1b1b1b;
}

.notif-link {
  color: #f87171;
  font-size: 11.5px;
  font-weight: 600;
}

.admin-badge {
  display: flex;
  align-items: center;
  gap: 6px;
  background: rgba(179, 0, 0, 0.15);
  border: 1px solid #8a0303;
  color: #ff6b6b;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.1em;
  padding: 5px 10px;
  border-radius: 6px;
  user-select: none;
  cursor: pointer;
  transition: background 0.15s ease, border-color 0.15s ease;
}

.admin-badge:hover {
  background: rgba(179, 0, 0, 0.28);
  border-color: #b30000;
}

.admin-badge__dot {
  width: 6px;
  height: 6px;
  background: #ff3333;
  border-radius: 50%;
}

.bell-wrapper {
  position: relative;
  display: flex;
  align-items: center;
}

.notification-badge {
  position: absolute;
  top: -2px;
  right: -2px;
  width: 7px;
  height: 7px;
  background: #b30000;
  border-radius: 50%;
  border: 1px solid #181818;
}

.btn-logout-top {
  background: #242424;
  border: 1px solid #333333;
  color: #cccccc;
  font-size: 12px;
  font-weight: 600;
  padding: 6px 12px;
  border-radius: 6px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.btn-logout-top:hover {
  background: #8a0303;
  color: #ffffff;
  border-color: #b30000;
}

@media (max-width: 900px) {
  .topbar__hamburger {
    display: flex;
  }
  .search-box {
    display: none;
  }
  .date-pill {
    display: none;
  }
}
</style>
