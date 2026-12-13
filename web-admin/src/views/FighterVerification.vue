<script setup>
import { ref, computed, onMounted } from 'vue';
import StatusBadge from '../components/StatusBadge.vue';
import { fighters as seed } from '../services/mockData.js';
import api from '../services/api.js';

const fightersList = ref(
  seed.map((f) => ({
    ...f,
    status: f.status === 'Rejected' ? 'Banned' : 'Active',
  })),
);
const currentFilter = ref('Semua');
const searchQuery = ref('');
const selectedFighter = ref(fightersList.value[0]);
const banReason = ref('');
const showBanModal = ref(false);
const showResetModal = ref(false);
const newPassword = ref('');
const resetMessage = ref('');
const showDeleteModal = ref(false);
const actionLoading = ref(false);
const previewDoc = ref(null);

function openDocumentPreview() {
  if (!selectedFighter.value) return;
  const f = selectedFighter.value;
  const hasPhoto = Boolean(f.idCardUrl && (f.idCardUrl.startsWith('data:image') || f.idCardUrl.startsWith('http')));
  previewDoc.value = {
    title: 'Kartu Tanda Penduduk (KTP)',
    icon: '🪪',
    fighter: f.name,
    imageUrl: hasPhoto ? f.idCardUrl : '',
    fileUrl: hasPhoto ? 'Foto KTP terunggah dari aplikasi mobile' : (f.idCardUrl || 'Belum diunggah'),
    summary: 'Verifikasi identitas, usia minimal 18 tahun, dan kecocokan domisili.',
    details: [
      { label: 'Nama Sesuai KTP', value: f.name },
      { label: 'Sasana / Kota', value: f.gym },
      { label: 'Telepon Terdaftar', value: f.phone || '-' },
    ],
  };
}

const filterTabs = computed(() => [
  { label: 'Semua', count: fightersList.value.length },
  { label: 'Aktif', count: fightersList.value.filter((f) => f.status === 'Active').length },
  { label: 'Disuspend', count: fightersList.value.filter((f) => f.status === 'Suspended').length },
  { label: 'Dibanned', count: fightersList.value.filter((f) => f.status === 'Banned').length },
]);

async function loadRealFighters() {
  try {
    const res = await api.get('/fighters/admin-list');
    if (res.data && res.data.length > 0) {
      const mapped = res.data.map((f) => ({
        id: f.id,
        name: f.full_name || f.username,
        nickname: f.nickname || f.username,
        username: f.username || '-',
        email: f.email || '-',
        lastResetPassword: '',
        gym: f.gym || (f.city ? `${f.city} (Mandiri)` : 'Mandiri / Bebas'),
        weightClass: f.weight_class || 'Catchweight',
        weightKg: f.weight_kg || 70,
        record: `${f.wins || 0}-${f.losses || 0}-${f.draws || 0}`,
        status: f.verification_status === 'Banned' ? 'Banned' : (f.verification_status === 'Suspended' ? 'Suspended' : 'Active'),
        banReason: f.rejection_reason || '',
        idCardUrl: f.ktp_image_url || '',
        medicalCertUrl: '/mock/med_rambo.pdf',
        sparringVideoUrl: 'https://youtube.com',
        joinedDate: f.created_at ? new Date(f.created_at).toLocaleDateString('id-ID') : '2026-11-20',
        phone: f.phone || '-',
      }));
      fightersList.value = mapped;
      selectedFighter.value = fightersList.value[0];
    }
  } catch (err) {
    console.warn('Menggunakan data mock petarung:', err.message);
  }
}

onMounted(() => {
  loadRealFighters();
});

const filteredFighters = computed(() => {
  return fightersList.value.filter((f) => {
    // Tab filter
    if (currentFilter.value === 'Aktif' && f.status !== 'Active') return false;
    if (currentFilter.value === 'Disuspend' && f.status !== 'Suspended') return false;
    if (currentFilter.value === 'Dibanned' && f.status !== 'Banned') return false;

    // Search query
    if (!searchQuery.value) return true;
    const q = searchQuery.value.toLowerCase();
    return (
      f.name.toLowerCase().includes(q) ||
      f.nickname.toLowerCase().includes(q) ||
      f.gym.toLowerCase().includes(q)
    );
  });
});

function selectFighter(fighter) {
  selectedFighter.value = fighter;
}

async function unbanFighter() {
  if (!selectedFighter.value) return;
  const target = selectedFighter.value;
  try {
    await api.post(`/fighters/${target.id}/unban`);
  } catch (err) {
    console.warn('API unban fallback local:', err.message);
  }
  target.status = 'Active';
  target.banReason = '';
  const idx = fightersList.value.findIndex((f) => f.id === target.id);
  if (idx !== -1) {
    fightersList.value[idx].status = 'Active';
    fightersList.value[idx].banReason = '';
  }
}

async function confirmBan() {
  if (!selectedFighter.value || !banReason.value.trim()) return;
  const target = selectedFighter.value;
  const reason = banReason.value.trim();
  try {
    await api.post(`/fighters/${target.id}/ban`, { reason });
  } catch (err) {
    console.warn('API ban fallback local:', err.message);
  }
  target.status = 'Banned';
  target.banReason = reason;
  const idx = fightersList.value.findIndex((f) => f.id === target.id);
  if (idx !== -1) {
    fightersList.value[idx].status = 'Banned';
    fightersList.value[idx].banReason = reason;
  }
  showBanModal.value = false;
  banReason.value = '';
}

function openResetPasswordModal() {
  if (!selectedFighter.value) return;
  newPassword.value = '';
  resetMessage.value = '';
  showResetModal.value = true;
}

async function confirmResetPassword() {
  if (!selectedFighter.value || newPassword.value.trim().length < 6) return;
  actionLoading.value = true;
  resetMessage.value = '';
  const target = selectedFighter.value;
  const pwd = newPassword.value.trim();
  try {
    await api.post(`/fighters/${target.id}/reset-password`, { new_password: pwd });
    target.lastResetPassword = pwd;
    const idx = fightersList.value.findIndex((f) => f.id === target.id);
    if (idx !== -1) fightersList.value[idx].lastResetPassword = pwd;
    showResetModal.value = false;
    newPassword.value = '';
  } catch (err) {
    resetMessage.value = err?.response?.data?.detail || 'Gagal mereset password.';
  } finally {
    actionLoading.value = false;
  }
}

async function confirmDeleteFighter() {
  if (!selectedFighter.value) return;
  actionLoading.value = true;
  const target = selectedFighter.value;
  try {
    await api.delete(`/fighters/${target.id}`);
    fightersList.value = fightersList.value.filter((f) => f.id !== target.id);
    selectedFighter.value = fightersList.value[0] || null;
    showDeleteModal.value = false;
  } catch (err) {
    alert(err?.response?.data?.detail || 'Gagal menghapus akun petarung.');
  } finally {
    actionLoading.value = false;
  }
}
</script>

<template>
  <div class="fv">
    <!-- Header & Filter Tabs (Figma 3:1472) -->
    <div class="fv__header">
      <div>
        <h1 class="fv__title">Manajemen &amp; Berkas Fighter</h1>
        <p class="fv__subtitle muted">Periksa berkas identitas petarung amatir serta kelola status aktif atau ban akun</p>
      </div>

      <div class="fv__search">
        <input
          v-model="searchQuery"
          type="text"
          placeholder="Cari nama, julukan, atau sasana..."
          class="fv__search-input"
        />
      </div>
    </div>

    <!-- Filter Tab Bar -->
    <div class="tabs-bar">
      <button
        v-for="tab in filterTabs"
        :key="tab.label"
        class="tab-btn"
        :class="{ 'tab-btn--active': currentFilter === tab.label }"
        @click="currentFilter = tab.label"
      >
        <span>{{ tab.label }}</span>
        <span class="tab-badge">{{ tab.count }}</span>
      </button>
    </div>

    <!-- Split View: Table on Left, Detail Panel on Right (Figma 3:1472) -->
    <div class="fv__split">
      <!-- Left: Table of Fighters -->
      <div class="card fv__table-card">
        <div class="table-responsive">
          <table class="table">
            <thead>
              <tr>
                <th>Petarung</th>
                <th>Sasana</th>
                <th>Kelas</th>
                <th>Rekor</th>
                <th>Status</th>
                <th>Aksi</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="f in filteredFighters"
                :key="f.id"
                :class="{ 'row--selected': selectedFighter?.id === f.id }"
                @click="selectFighter(f)"
              >
                <td>
                  <div class="cell-fighter">
                    <div class="fighter-avatar">{{ f.name.charAt(0) }}</div>
                    <div>
                      <div class="fighter-name">{{ f.name }}</div>
                      <div class="fighter-nickname muted">"{{ f.nickname }}"</div>
                    </div>
                  </div>
                </td>
                <td class="muted">{{ f.gym }}</td>
                <td>{{ f.weightClass }} ({{ f.weightKg }} kg)</td>
                <td><span class="record-pill">{{ f.record }}</span></td>
                <td>
                  <span
                    class="badge"
                    :class="{
                      'badge--success': f.status === 'Active',
                      'badge--warning': f.status === 'Suspended',
                      'badge--danger': f.status === 'Banned',
                    }"
                  >
                    {{ f.status === 'Banned' ? 'Dibanned' : (f.status === 'Suspended' ? 'Suspend 7 Hari' : 'Aktif') }}
                  </span>
                </td>
                <td>
                  <button class="btn-inspect" @click.stop="selectFighter(f)">
                    Periksa
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <!-- Right: Detailed Verification Panel -->
      <aside v-if="selectedFighter" class="card fv__detail-card">
        <div class="detail__head">
          <div class="detail__profile">
            <div class="detail__avatar">{{ selectedFighter.name.charAt(0) }}</div>
            <div>
              <h2 class="detail__name">{{ selectedFighter.name }}</h2>
              <p class="detail__sub muted">"{{ selectedFighter.nickname }}" · {{ selectedFighter.gym }}</p>
            </div>
          </div>
          <span
            class="badge"
            :class="{
              'badge--success': selectedFighter.status === 'Verified',
              'badge--warning': selectedFighter.status === 'Awaiting Verification',
              'badge--danger': selectedFighter.status === 'Rejected',
            }"
          >
            {{ selectedFighter.status }}
          </span>
        </div>

        <div class="detail__stats-row">
          <div class="stat-mini">
            <span class="stat-mini__label">KELAS BERAT</span>
            <span class="stat-mini__value">{{ selectedFighter.weightClass }}</span>
          </div>
          <div class="stat-mini">
            <span class="stat-mini__label">BERAT AKTUAL</span>
            <span class="stat-mini__value">{{ selectedFighter.weightKg }} kg</span>
          </div>
          <div class="stat-mini">
            <span class="stat-mini__label">REKOR BERTANDING</span>
            <span class="stat-mini__value">{{ selectedFighter.record }}</span>
          </div>
          <div class="stat-mini">
            <span class="stat-mini__label">TELEPON</span>
            <span class="stat-mini__value">{{ selectedFighter.phone }}</span>
          </div>
        </div>

        <!-- Account & Password Info -->
        <div class="doc-card" style="margin-top: 12px; flex-direction: column; align-items: stretch; gap: 8px;">
          <div style="display: flex; justify-content: space-between; align-items: center;">
            <span class="stat-mini__label">AKUN &amp; PASSWORD</span>
            <button type="button" class="doc-link doc-link--btn" @click="openResetPasswordModal">Reset Password ↗</button>
          </div>
          <div style="display: flex; justify-content: space-between; font-size: 13px;">
            <span class="muted">Email</span>
            <strong>{{ selectedFighter.email || '-' }}</strong>
          </div>
          <div style="display: flex; justify-content: space-between; font-size: 13px;">
            <span class="muted">Username</span>
            <strong>{{ selectedFighter.username || selectedFighter.nickname }}</strong>
          </div>
          <div style="display: flex; justify-content: space-between; font-size: 13px;">
            <span class="muted">Password</span>
            <strong v-if="selectedFighter.lastResetPassword" style="color: #4ade80;">{{ selectedFighter.lastResetPassword }}</strong>
            <span v-else class="muted">Terenkripsi (bcrypt) — klik Reset</span>
          </div>
        </div>

        <hr class="divider" />

        <!-- Document Inspection Checklist -->
        <h3 class="section-title">Dokumen & Berkas Wajib</h3>

        <div class="docs-list">
          <!-- KTP Review Card -->
          <div class="doc-card">
            <div class="doc-card__info">
              <div class="doc-icon">🪪</div>
              <div>
                <div class="doc-name">Kartu Tanda Penduduk (KTP)</div>
                <div class="doc-meta muted">Verifikasi usia >= 18 tahun &amp; domisili Indonesia</div>
              </div>
            </div>
            <button type="button" class="doc-link doc-link--btn" @click="openDocumentPreview()">Pratinjau KTP ↗</button>
          </div>
        </div>

        <!-- Action CTAs -->
        <div class="detail__actions">
          <button
            v-if="selectedFighter.status === 'Banned' || selectedFighter.status === 'Suspended'"
            class="btn btn--primary btn--full"
            @click="unbanFighter"
          >
            Buka Ban (Aktifkan Kembali)
          </button>
          <button
            v-else
            class="btn btn--danger btn--full"
            @click="showBanModal = true"
          >
            Ban Petarung
          </button>

          <button
            type="button"
            class="btn btn--secondary btn--full"
            style="margin-top: 8px; color: #f87171; border-color: rgba(248, 113, 113, 0.35);"
            @click="showDeleteModal = true"
          >
            Hapus Akun User Permanen
          </button>
        </div>
      </aside>
    </div>

    <!-- Ban Reason Modal -->
    <div v-if="showBanModal" class="modal-backdrop" @click="showBanModal = false">
      <div class="modal-card" @click.stop>
        <h2 class="modal-title">Ban Akun Petarung</h2>
        <p class="modal-desc muted">Tuliskan alasan pelanggaran agar petarung tidak bisa login atau mengikuti laga.</p>
        <textarea
          v-model="banReason"
          rows="4"
          class="modal-textarea"
          placeholder="Contoh: Identitas KTP palsu, usia di bawah 18 tahun, atau pelanggaran sportivitas..."
        ></textarea>
        <div class="modal-actions">
          <button class="btn btn--secondary" @click="showBanModal = false">Batal</button>
          <button class="btn btn--danger" @click="confirmBan">Konfirmasi Ban Petarung</button>
        </div>
      </div>
    </div>

    <!-- Reset Password Modal -->
    <div v-if="showResetModal" class="modal-backdrop" @click="showResetModal = false">
      <div class="modal-card" @click.stop>
        <h2 class="modal-title">Reset Password Petarung</h2>
        <p class="modal-desc muted">
          Password lama tersimpan dalam bentuk hash bcrypt terenkripsi. Masukkan password baru untuk
          <strong>{{ selectedFighter?.name }}</strong> (minimal 6 karakter).
        </p>
        <input
          v-model="newPassword"
          type="text"
          placeholder="Contoh: baku1234"
          class="fv__search-input"
          style="width: 100%; margin-bottom: 10px;"
        />
        <p v-if="resetMessage" style="color: #f87171; font-size: 12px; margin-bottom: 8px;">{{ resetMessage }}</p>
        <div class="modal-actions">
          <button class="btn btn--secondary" @click="showResetModal = false">Batal</button>
          <button
            class="btn btn--primary"
            :disabled="actionLoading || newPassword.trim().length < 6"
            @click="confirmResetPassword"
          >
            {{ actionLoading ? 'Menyimpan...' : 'Simpan Password Baru' }}
          </button>
        </div>
      </div>
    </div>

    <!-- Delete Account Confirmation Modal -->
    <div v-if="showDeleteModal" class="modal-backdrop" @click="showDeleteModal = false">
      <div class="modal-card" @click.stop>
        <h2 class="modal-title">Hapus Akun Permanen</h2>
        <p class="modal-desc muted">
          Yakin ingin menghapus akun <strong>{{ selectedFighter?.name }}</strong> ({{ selectedFighter?.email || selectedFighter?.nickname }})?
          Semua data pertandingan, chat, laporan, dan swipe milik akun ini akan dihapus permanen.
        </p>
        <div class="modal-actions">
          <button class="btn btn--secondary" @click="showDeleteModal = false">Batal</button>
          <button
            class="btn btn--danger"
            :disabled="actionLoading"
            @click="confirmDeleteFighter"
          >
            {{ actionLoading ? 'Menghapus...' : 'Ya, Hapus Permanen' }}
          </button>
        </div>
      </div>
    </div>

    <!-- Document Preview Modal -->
    <div v-if="previewDoc" class="modal-backdrop" @click="previewDoc = null">
      <div class="modal-card" @click.stop>
        <h2 class="modal-title">{{ previewDoc.icon }} {{ previewDoc.title }}</h2>
        <p class="modal-desc muted">{{ previewDoc.summary }}</p>

        <div class="doc-preview-box">
          <div v-if="previewDoc.imageUrl" class="doc-preview-media">
            <img :src="previewDoc.imageUrl" :alt="previewDoc.title" class="doc-preview-img" />
          </div>
          <div v-else-if="previewDoc.optionalMedia" class="doc-preview-empty muted">
            Tidak melampirkan foto surat sehat (bersifat opsional untuk petarung amatir).
          </div>
          <div v-else-if="previewDoc.title.includes('KTP')" class="doc-preview-empty muted">
            Foto KTP belum diunggah oleh petarung ini.
          </div>
          <div v-for="d in previewDoc.details" :key="d.label" class="doc-preview-row">
            <span class="muted">{{ d.label }}</span>
            <strong>{{ d.value }}</strong>
          </div>
          <div class="doc-preview-row">
            <span class="muted">Lokasi Berkas</span>
            <span class="doc-preview-path">{{ previewDoc.fileUrl }}</span>
          </div>
        </div>

        <div class="modal-actions">
          <button type="button" class="btn btn--secondary" @click="previewDoc = null">Tutup</button>
          <a
            v-if="previewDoc.isExternal"
            :href="previewDoc.fileUrl"
            target="_blank"
            rel="noopener noreferrer"
            class="btn btn--primary"
          >
            Buka Tautan Video ↗
          </a>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.fv {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.doc-link--btn {
  background: transparent;
  border: none;
  padding: 0;
  cursor: pointer;
  font: inherit;
}

.doc-preview-box {
  background: #141414;
  border: 1px solid #2c2c2c;
  border-radius: 8px;
  padding: 12px 14px;
  margin-bottom: 16px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 13px;
}

.doc-preview-row {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.doc-preview-path {
  font-family: monospace;
  font-size: 12px;
  color: #a3a3a3;
}

.doc-preview-media {
  margin-bottom: 6px;
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid #2e2e2e;
  background: #0d0d0d;
}

.doc-preview-img {
  width: 100%;
  max-height: 240px;
  object-fit: contain;
  display: block;
}

.doc-preview-empty {
  padding: 18px 12px;
  text-align: center;
  font-size: 12.5px;
  border: 1px dashed #333333;
  border-radius: 8px;
  margin-bottom: 6px;
}

.fv__header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
}

.fv__title {
  font-family: var(--font-display, 'Anton', sans-serif);
  font-size: 26px;
  letter-spacing: 0.04em;
  color: #ffffff;
  margin: 0;
}

.fv__subtitle {
  font-size: 13px;
  color: #888888;
  margin: 4px 0 0;
}

.fv__search-input {
  background: #181818;
  border: 1px solid #2e2e2e;
  border-radius: 8px;
  color: #f5f5f5;
  padding: 9px 14px;
  font-size: 13px;
  width: 280px;
  max-width: 100%;
  outline: none;
}

.fv__search-input:focus {
  border-color: #b30000;
}

/* Tabs */
.tabs-bar {
  display: flex;
  gap: 8px;
  border-bottom: 1px solid #262626;
  padding-bottom: 8px;
}

.tab-btn {
  background: transparent;
  border: none;
  color: #888888;
  font-size: 13px;
  font-weight: 600;
  padding: 8px 14px;
  border-radius: 6px;
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 8px;
  transition: all 0.15s ease;
}

.tab-btn:hover {
  color: #ffffff;
  background: #202020;
}

.tab-btn--active {
  color: #ffffff;
  background: #262626;
}

.tab-badge {
  font-size: 11px;
  font-weight: 700;
  padding: 2px 6px;
  border-radius: 999px;
  background: #333333;
  color: #cccccc;
}

.tab-btn--active .tab-badge {
  background: #8a0303;
  color: #ffffff;
}

/* Split view */
.fv__split {
  display: grid;
  grid-template-columns: 1fr 400px;
  gap: 20px;
  align-items: start;
}

.card {
  background: #181818;
  border: 1px solid #282828;
  border-radius: 12px;
  padding: 20px;
}

.fv__table-card {
  padding: 0;
  overflow: hidden;
}

.table-responsive {
  overflow-x: auto;
}

.table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
  text-align: left;
}

.table th {
  background: #1e1e1e;
  color: #888888;
  font-size: 11.5px;
  font-weight: 600;
  padding: 12px 14px;
  border-bottom: 1px solid #282828;
  text-transform: uppercase;
}

.table td {
  padding: 12px 14px;
  border-bottom: 1px solid #222222;
  color: #e0e0e0;
  cursor: pointer;
}

.table tbody tr:hover {
  background: #202020;
}

.table tbody tr.row--selected {
  background: rgba(179, 0, 0, 0.12);
  border-left: 3px solid #b30000;
}

.cell-fighter {
  display: flex;
  align-items: center;
  gap: 10px;
}

.fighter-avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: #2a2a2a;
  color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  font-size: 13px;
}

.fighter-name {
  font-weight: 600;
  color: #ffffff;
}

.fighter-nickname {
  font-size: 11.5px;
  color: #888888;
}

.record-pill {
  font-size: 11.5px;
  font-weight: 700;
  padding: 2px 7px;
  border-radius: 4px;
  background: #242424;
  color: #e0e0e0;
  white-space: nowrap;
  display: inline-block;
}

.badge {
  font-size: 11px;
  font-weight: 700;
  padding: 3px 8px;
  border-radius: 4px;
  display: inline-block;
}

.badge--success {
  background: rgba(34, 197, 94, 0.12);
  color: #4ade80;
  border: 1px solid rgba(34, 197, 94, 0.3);
}

.badge--warning {
  background: rgba(245, 158, 11, 0.12);
  color: #fbbf24;
  border: 1px solid rgba(245, 158, 11, 0.3);
}

.badge--danger {
  background: rgba(239, 68, 68, 0.12);
  color: #f87171;
  border: 1px solid rgba(239, 68, 68, 0.3);
}

.btn-inspect {
  background: #262626;
  border: 1px solid #363636;
  color: #f0f0f0;
  padding: 4px 10px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.btn-inspect:hover {
  background: #b30000;
  color: #ffffff;
}

/* Detail panel */
.fv__detail-card {
  position: sticky;
  top: 84px;
}

.detail__head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 16px;
}

.detail__profile {
  display: flex;
  align-items: center;
  gap: 12px;
}

.detail__avatar {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  background: #8a0303;
  color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  font-weight: 800;
}

.detail__name {
  font-size: 16px;
  font-weight: 700;
  color: #ffffff;
  margin: 0;
}

.detail__sub {
  font-size: 12px;
  color: #888888;
  margin: 2px 0 0;
}

.detail__stats-row {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10px;
  background: #141414;
  padding: 12px;
  border-radius: 8px;
  border: 1px solid #222222;
}

.stat-mini {
  display: flex;
  flex-direction: column;
}

.stat-mini__label {
  font-size: 10px;
  font-weight: 700;
  color: #666666;
  letter-spacing: 0.05em;
}

.stat-mini__value {
  font-size: 13px;
  font-weight: 600;
  color: #e0e0e0;
}

.divider {
  border: none;
  border-top: 1px solid #262626;
  margin: 16px 0;
}

.section-title {
  font-size: 13.5px;
  font-weight: 700;
  color: #f5f5f5;
  margin: 0 0 12px;
}

.docs-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 20px;
}

.doc-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 12px;
  background: #1e1e1e;
  border: 1px solid #2b2b2b;
  border-radius: 8px;
}

.doc-card__info {
  display: flex;
  align-items: center;
  gap: 10px;
}

.doc-icon {
  font-size: 18px;
}

.doc-name {
  font-size: 12.5px;
  font-weight: 600;
  color: #ffffff;
}

.doc-meta {
  font-size: 10.5px;
  color: #888888;
}

.doc-link {
  font-size: 11.5px;
  font-weight: 600;
  color: #ff5252;
  text-decoration: none;
}

.doc-link:hover {
  text-decoration: underline;
}

.detail__actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.btn--full {
  width: 100%;
  justify-content: center;
}

.btn--danger {
  background: #331515;
  border: 1px solid #551c1c;
  color: #ff6666;
}

.btn--danger:hover:not(:disabled) {
  background: #4a1c1c;
}

/* Modal */
.modal-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.75);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 100;
  padding: 20px;
}

.modal-card {
  background: #1c1c1c;
  border: 1px solid #333333;
  border-radius: 12px;
  padding: 24px;
  width: 100%;
  max-width: 440px;
}

.modal-title {
  font-size: 17px;
  font-weight: 700;
  color: #ffffff;
  margin: 0 0 6px;
}

.modal-desc {
  font-size: 12.5px;
  color: #888888;
  margin: 0 0 16px;
}

.modal-textarea {
  width: 100%;
  background: #141414;
  border: 1px solid #333333;
  border-radius: 8px;
  color: #f5f5f5;
  padding: 10px 12px;
  font-size: 13px;
  outline: none;
  resize: vertical;
  margin-bottom: 16px;
}

.modal-textarea:focus {
  border-color: #b30000;
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

@media (max-width: 1100px) {
  .fv__split {
    grid-template-columns: 1fr;
  }
}

.fv__split > * {
  min-width: 0;
}

@media (max-width: 640px) {
  .fv__search-input {
    width: 100%;
  }
}
</style>
