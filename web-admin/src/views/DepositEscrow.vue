<script setup>
import { ref, computed, onMounted } from 'vue';
import { escrows as seed } from '../services/mockData.js';
import api from '../services/api.js';

// State reaktif Vue: menyimpan daftar transaksi escrow dari API dan tab filter aktif
const escrowsList = ref([]);
const filter = ref('Semua');
const selectedReceipt = ref(null);
const loading = ref(false);

const filters = ['Semua', 'Deposit Ditahan', 'Dikembalikan', 'Dikembalikan 50% (No-Show)', 'Kompensasi 150%'];

function parseRupiah(val) {
  const num = Number(String(val || '0').replace(/[^0-9]/g, ''));
  return Number.isNaN(num) ? 0 : num;
}

function formatRupiah(num) {
  return 'Rp' + Number(num || 0).toLocaleString('id-ID');
}

// Computed Vue: otomatis menghitung total rupiah ditahan, dikembalikan, dan kasus no-show setiap escrowsList berubah
const escrowStats = computed(() => {
  const locked = escrowsList.value.filter((e) => e.status === 'Deposit Ditahan');
  const refunded = escrowsList.value.filter((e) => e.status === 'Dikembalikan' || e.status === 'Dikembalikan 50% (No-Show)' || e.status === 'Kompensasi 150%');
  const noShow = escrowsList.value.filter((e) => String(e.status || '').includes('No-Show') || String(e.status || '').includes('Kompensasi'));

  const lockedTotal = locked.reduce((acc, item) => acc + parseRupiah(item.amount), 0);
  const refundedTotal = refunded.reduce((acc, item) => acc + parseRupiah(item.amount), 0);

  return {
    lockedCount: locked.length,
    lockedTotal: formatRupiah(lockedTotal),
    refundedCount: refunded.length,
    refundedTotal: formatRupiah(refundedTotal),
    noShowCount: noShow.length,
  };
});

// Panggil API backend (/payment/escrow-ledger) untuk mengambil data transaksi escrow asli dari server Railway
async function loadRealEscrows() {
  loading.value = true;
  try {
    const res = await api.get('/payment/escrow-ledger');
    if (Array.isArray(res.data)) {
      escrowsList.value = res.data.map((item) => ({
        ...item,
        date: item.date ? new Date(item.date).toLocaleString('id-ID') : '-',
      }));
    }
  } catch (err) {
    console.warn('Menggunakan data fallback escrow:', err.message);
    escrowsList.value = seed.map((item) => ({
      ...item,
      amount: 'Rp50.000',
      method: 'Midtrans QRIS / VA Otomatis',
      payoutTarget: 'QRIS / Rekening Terdaftar',
      status: item.status || 'Deposit Ditahan',
    }));
  } finally {
    loading.value = false;
  }
}

// Lifecycle hook: otomatis jalankan loadRealEscrows() begitu halaman Deposit & Escrow dibuka
onMounted(() => {
  loadRealEscrows();
});

// Computed Vue: menyaring baris tabel secara instan sesuai tab filter yang dipilih tanpa reload halaman
const filteredEscrows = computed(() => {
  if (filter.value === 'Semua') return escrowsList.value;
  return escrowsList.value.filter((e) => e.status === filter.value);
});

function openDetail(item) {
  selectedReceipt.value = item;
}
</script>

<template>
  <div class="escrow-view">
    <!-- Header (Figma 3:1905) -->
    <div class="escrow__header">
      <div>
        <h1 class="escrow__title">Monitoring Escrow &amp; Auto-Refund</h1>
        <p class="escrow__subtitle muted">
          Pembayaran deposit &amp; pengembalian dana Rp50.000 berjalan otomatis oleh sistem — admin hanya bertugas mengawasi
        </p>
      </div>
      <!-- Tombol Refresh: panggil ulang API untuk memuat transaksi escrow terbaru -->
      <button class="btn btn--secondary" @click="loadRealEscrows()">
        ⚡ Refresh Ledger Otomatis
      </button>
    </div>

    <!-- Kartu Ringkasan Escrow: klik kartu untuk langsung memfilter tabel -->
    <div class="escrow__stats grid">
      <button
        type="button"
        class="stat-box stat-box--btn"
        :class="{ 'stat-box--active': filter === 'Deposit Ditahan' }"
        @click="filter = 'Deposit Ditahan'"
      >
        <div class="stat-box__label">TOTAL ESCROW DITAHAN</div>
        <div class="stat-box__val text-danger">{{ escrowStats.lockedTotal }}</div>
        <div class="stat-box__sub muted">{{ escrowStats.lockedCount }} deposit aktif ditahan sistem</div>
      </button>
      <button
        type="button"
        class="stat-box stat-box--btn"
        :class="{ 'stat-box--active': filter === 'Dikembalikan' }"
        @click="filter = 'Dikembalikan'"
      >
        <div class="stat-box__label">AUTO-REFUND SELESAI</div>
        <div class="stat-box__val text-success">{{ escrowStats.refundedTotal }}</div>
        <div class="stat-box__sub muted">{{ escrowStats.refundedCount }} pengembalian otomatis selesai</div>
      </button>
      <button
        type="button"
        class="stat-box stat-box--btn"
        :class="{ 'stat-box--active': filter === 'Dikembalikan 50% (No-Show)' }"
        @click="filter = 'Dikembalikan 50% (No-Show)'"
      >
        <div class="stat-box__label">PENALTI NO-SHOW / KOMPENSASI</div>
        <div class="stat-box__val text-warning">{{ escrowStats.noShowCount }} Kasus</div>
        <div class="stat-box__sub muted">Diproses otomatis sesuai aturan</div>
      </button>
      <button
        type="button"
        class="stat-box stat-box--btn"
        :class="{ 'stat-box--active': filter === 'Semua' }"
        @click="filter = 'Semua'; loadRealEscrows()"
      >
        <div class="stat-box__label">MODE GATEWAY</div>
        <div class="stat-box__val text-info">Otomatis</div>
        <div class="stat-box__sub muted">Midtrans · Klik untuk lihat semua &amp; muat ulang</div>
      </button>
    </div>

    <!-- Filter toolbar -->
    <div class="toolbar">
      <button
        v-for="f in filters"
        :key="f"
        class="chip"
        :class="{ 'chip--active': filter === f }"
        @click="filter = f"
      >
        {{ f }}
      </button>
    </div>

    <!-- Escrow Ledger Table -->
    <div class="card table-card">
      <div class="table-responsive">
        <table class="table">
          <thead>
            <tr>
              <th>ID Transaksi</th>
              <th>ID Bout</th>
              <th>Fighter</th>
              <th>Nominal</th>
              <th>Metode Pembayaran</th>
              <th>Tujuan Auto-Refund</th>
              <th>Waktu</th>
              <th>Status</th>
              <th>Detail</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="!loading && filteredEscrows.length === 0">
              <td colspan="9" class="muted" style="text-align: center; padding: 28px;">
                Belum ada transaksi deposit escrow pada filter ini.
              </td>
            </tr>
            <tr v-for="e in filteredEscrows" :key="e.id">
              <td class="cell-id"><strong>{{ e.id }}</strong></td>
              <td class="muted">{{ e.boutId }}</td>
              <td><strong>{{ e.fighterName }}</strong></td>
              <td class="cell-amount">{{ e.amount }}</td>
              <td>
                <span class="method-pill">{{ e.method }}</span>
              </td>
              <td class="muted text-sm">{{ e.payoutTarget || 'QRIS / Rekening Terdaftar' }}</td>
              <td class="muted cell-time">{{ e.date }}</td>
              <td>
                <span
                  class="badge"
                  :class="{
                    'badge--success': e.status === 'Dikembalikan' || e.status === 'Kompensasi 150%',
                    'badge--warning': e.status === 'Deposit Ditahan',
                  }"
                >
                  {{ e.status }}
                </span>
              </td>
              <td>
                <button class="btn-receipt-preview" @click="openDetail(e)">
                  Lihat Detail
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- Receipt Preview Modal -->
    <div v-if="selectedReceipt" class="modal-backdrop" @click="selectedReceipt = null">
      <div class="modal-card" @click.stop>
        <div class="modal-head">
          <div>
            <h2 class="modal-title">Detail Transaksi Escrow Otomatis</h2>
            <p class="modal-desc muted">{{ selectedReceipt.id }} · {{ selectedReceipt.boutId }}</p>
          </div>
          <span
            class="badge"
            :class="{
              'badge--success': selectedReceipt.status === 'Dikembalikan' || selectedReceipt.status === 'Kompensasi 150%',
              'badge--warning': selectedReceipt.status === 'Deposit Ditahan',
            }"
          >
            {{ selectedReceipt.status }}
          </span>
        </div>

        <div class="receipt-mock">
          <div class="receipt-bank">MIDTRANS GATEWAY · BAKU PICAH ESCROW</div>
          <div class="receipt-val">{{ selectedReceipt.amount }}</div>
          <div class="receipt-row">
            <span class="muted">Petarung</span>
            <span>{{ selectedReceipt.fighterName }}</span>
          </div>
          <div class="receipt-row">
            <span class="muted">Tujuan Auto-Refund</span>
            <span>{{ selectedReceipt.payoutTarget || 'QRIS / Rekening Terdaftar' }}</span>
          </div>
          <div class="receipt-row">
            <span class="muted">Metode</span>
            <span>{{ selectedReceipt.method }}</span>
          </div>
          <div class="receipt-row">
            <span class="muted">Waktu Transaksi</span>
            <span>{{ selectedReceipt.date }}</span>
          </div>
          <div v-if="selectedReceipt.refundNotes" class="receipt-row">
            <span class="muted">Catatan Sistem</span>
            <span>{{ selectedReceipt.refundNotes }}</span>
          </div>
        </div>

        <div class="modal-actions">
          <button class="btn btn--secondary" @click="selectedReceipt = null">Tutup</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.escrow-view {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.escrow__header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
}

.escrow-view > * {
  min-width: 0;
}

.escrow__title {
  font-family: var(--font-display, 'Anton', sans-serif);
  font-size: 26px;
  letter-spacing: 0.04em;
  color: #ffffff;
  margin: 0;
}

.escrow__subtitle {
  font-size: 13px;
  color: #888888;
  margin: 4px 0 0;
}

/* Stats */
.escrow__stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}

.stat-box {
  background: #181818;
  border: 1px solid #282828;
  border-radius: 10px;
  padding: 16px 18px;
}

.stat-box__label {
  font-size: 10.5px;
  font-weight: 700;
  color: #888888;
  letter-spacing: 0.05em;
  margin-bottom: 6px;
}

.stat-box__val {
  font-size: 22px;
  font-weight: 800;
  margin-bottom: 4px;
}

.stat-box__sub {
  font-size: 11.5px;
}

.stat-box--btn {
  width: 100%;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.15s ease, transform 0.15s ease;
}

.stat-box--btn:hover {
  border-color: #b30000;
  transform: translateY(-2px);
}

.stat-box--active {
  border-color: #b30000;
}

.text-danger { color: #ff5252; }
.text-warning { color: #fbbf24; }
.text-success { color: #4ade80; }
.text-info { color: #60a5fa; }

/* Toolbar */
.toolbar {
  display: flex;
  gap: 8px;
}

.chip {
  background: #181818;
  border: 1px solid #2e2e2e;
  color: #888888;
  padding: 8px 14px;
  border-radius: 6px;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
}

.chip--active {
  background: #282828;
  color: #ffffff;
  border-color: #555555;
}

/* Table */
.card {
  background: #181818;
  border: 1px solid #282828;
  border-radius: 12px;
}

.table-card {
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
  padding: 14px 14px;
  border-bottom: 1px solid #222222;
  color: #e0e0e0;
}

.cell-id {
  font-family: monospace;
  color: #ff6666;
}

.cell-amount {
  font-weight: 700;
  color: #4ade80;
}

.method-pill {
  font-size: 11.5px;
  padding: 3px 8px;
  background: #222222;
  border: 1px solid #333333;
  border-radius: 4px;
  color: #d1d1d1;
}

.cell-time {
  font-size: 11.5px;
}

.btn-receipt-preview {
  background: #252525;
  border: 1px solid #353535;
  color: #f0f0f0;
  padding: 5px 10px;
  border-radius: 6px;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.btn-receipt-preview:hover {
  background: #333333;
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

.btn-sm {
  padding: 4px 12px;
  font-size: 12px;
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
  max-width: 480px;
}

.modal-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 16px;
}

.modal-title {
  font-size: 17px;
  font-weight: 700;
  color: #ffffff;
  margin: 0;
}

.modal-desc {
  font-size: 12px;
  color: #888888;
  margin: 2px 0 0;
}

.receipt-mock {
  background: #131313;
  border: 1px dashed #3a3a3a;
  border-radius: 8px;
  padding: 16px;
  margin-bottom: 20px;
}

.receipt-bank {
  font-size: 11px;
  font-weight: 800;
  color: #888888;
  letter-spacing: 0.05em;
  text-align: center;
  margin-bottom: 8px;
}

.receipt-val {
  font-size: 26px;
  font-weight: 800;
  color: #4ade80;
  text-align: center;
  margin-bottom: 16px;
  border-bottom: 1px solid #222222;
  padding-bottom: 12px;
}

.receipt-row {
  display: flex;
  justify-content: space-between;
  padding: 5px 0;
  font-size: 12.5px;
}

.ref-code {
  font-family: monospace;
  color: #ff6666;
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

@media (max-width: 1000px) {
  .escrow__stats {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 600px) {
  .escrow__stats {
    grid-template-columns: 1fr;
  }
}
</style>
