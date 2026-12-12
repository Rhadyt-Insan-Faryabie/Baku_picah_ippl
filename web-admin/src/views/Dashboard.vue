<script setup>
import { ref, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import StatCard from '../components/StatCard.vue';
import StatusBadge from '../components/StatusBadge.vue';
import PageHeader from '../components/PageHeader.vue';
import api from '../services/api.js';

const router = useRouter();
const urgentBouts = ref([]);
const totalBoutsCount = ref(0);
const stats = ref([
  { label: 'Fighter aktif', value: '0', delta: 'Memuat data...', tone: 'success' },
  { label: 'Menunggu verifikasi', value: '0', delta: 'Prioritas KTP & data', tone: 'warning' },
  { label: 'Bout terjadwal', value: '0', delta: '0 terkonfirmasi', tone: 'info' },
  { label: 'Deposit ditahan', value: 'Rp0', delta: '100% aman di escrow', tone: 'danger' },
]);
const recentLogs = ref([]);

function normalizeBoutStatus(st) {
  if (st === 'pending' || st === 'accepted') return 'Opponent Accepted';
  if (st === 'awaiting_admin' || st === 'approved' || st === 'confirmed') return 'Confirmed';
  if (st === 'completed') return 'Completed';
  if (st === 'rejected' || st === 'cancelled') return 'Cancelled';
  return st;
}

onMounted(async () => {
  try {
    const [fightersRes, boutsRes, escrowRes] = await Promise.allSettled([
      api.get('/fighters/list'),
      api.get('/bout/'),
      api.get('/payment/escrow-ledger'),
    ]);

    const fighters = fightersRes.status === 'fulfilled' && Array.isArray(fightersRes.value.data)
      ? fightersRes.value.data
      : [];
    const boutsData = boutsRes.status === 'fulfilled' && Array.isArray(boutsRes.value.data)
      ? boutsRes.value.data
      : [];
    const escrows = escrowRes.status === 'fulfilled' && Array.isArray(escrowRes.value.data)
      ? escrowRes.value.data
      : [];

    const activeFighters = fighters.filter((f) => f.verification_status !== 'Banned');
    const awaitingVerify = fighters.filter((f) => f.verification_status === 'Awaiting Verification');
    const confirmedBouts = boutsData.filter((b) => ['approved', 'confirmed'].includes(b.status));
    const heldTotal = escrows
      .filter((e) => e.status === 'Ditahan')
      .reduce((acc, e) => acc + (Number(e.amount_held) || 0), 0);

    totalBoutsCount.value = boutsData.length;

    stats.value = [
      {
        label: 'Fighter aktif',
        value: String(activeFighters.length),
        delta: `${fighters.length} total terdaftar`,
        tone: 'success',
      },
      {
        label: 'Menunggu verifikasi',
        value: String(awaitingVerify.length),
        delta: 'Prioritas KTP & berkas',
        tone: 'warning',
      },
      {
        label: 'Bout terjadwal',
        value: String(boutsData.length),
        delta: `${confirmedBouts.length} laga terkonfirmasi`,
        tone: 'info',
      },
      {
        label: 'Deposit ditahan',
        value: `Rp${heldTotal.toLocaleString('id-ID')}`,
        delta: '100% aman di escrow',
        tone: 'danger',
      },
    ];

    urgentBouts.value = boutsData.slice(0, 5).map((b) => ({
      id: `BT-${String(b.id).padStart(4, '0')}`,
      fighterA: b.challenger?.full_name || b.challenger?.username || `Fighter #${b.challenger_id}`,
      fighterB: b.opponent?.full_name || b.opponent?.username || `Fighter #${b.opponent_id}`,
      weight: b.weight_class || 'Catchweight',
      location: b.venue_name || b.location || 'Lokasi Bebas',
      depositTotal: `Rp${((b.deposit_amount === 150000 ? 50000 : (b.deposit_amount || 50000)) * 2).toLocaleString('id-ID')}`,
      checkEscrowA: Boolean(b.challenger_deposit_paid),
      checkEscrowB: Boolean(b.opponent_deposit_paid),
      status: normalizeBoutStatus(b.status),
    }));

    const logs = [];
    boutsData.slice(0, 3).forEach((b) => {
      const a = b.challenger?.full_name || b.challenger?.username || `Fighter #${b.challenger_id}`;
      const o = b.opponent?.full_name || b.opponent?.username || `Fighter #${b.opponent_id}`;
      logs.push({
        time: b.created_at ? new Date(b.created_at).toLocaleTimeString('id-ID', { hour: '2-digit', minute: '2-digit' }) + ' WITA' : 'Terbaru',
        text: `Bout BT-${String(b.id).padStart(4, '0')}: ${a} vs ${o} (${normalizeBoutStatus(b.status)})`,
        type: 'bout',
      });
    });
    fighters.slice(0, 2).forEach((f) => {
      logs.push({
        time: f.created_at ? new Date(f.created_at).toLocaleDateString('id-ID') : 'Terbaru',
        text: `Petarung terdaftar: ${f.full_name || f.username} (${f.city || 'Indonesia'})`,
        type: 'fighter',
      });
    });
    recentLogs.value = logs;
  } catch (err) {
    console.warn('Gagal memuat ringkasan:', err.message);
  }
});

function openLogTarget(log) {
  const routeMap = {
    escrow: 'escrow',
    fighter: 'fighters',
    bout: 'bouts',
    dispute: 'arbitration',
  };
  router.push({ name: routeMap[log.type] || 'dashboard' });
}

function openStatTarget(stat) {
  const label = String(stat.label || '').toLowerCase();
  if (label.includes('deposit') || label.includes('escrow')) {
    router.push({ name: 'escrow' });
  } else if (label.includes('bout')) {
    router.push({ name: 'bouts' });
  } else {
    router.push({ name: 'fighters' });
  }
}
</script>

<template>
  <div class="dash">
    <!-- Header Hero Banner (Figma 3:1256) -->
    <div class="dash__hero">
      <div class="dash__hero-content">
        <div class="dash__tag">CONTROL ROOM · WORKSPACE</div>
        <h1 class="dash__title">CONTROL THE ARENA</h1>
        <p class="dash__desc">
          Pantau verifikasi petarung, jadwal laga aktif, dan status pencairan deposit secara real-time.
        </p>
      </div>
      <div class="dash__hero-actions">
        <button class="btn btn--primary" @click="router.push({ name: 'bouts' })">
          Tinjau Bout ({{ totalBoutsCount }})
        </button>
        <button class="btn btn--secondary" @click="router.push({ name: 'escrow' })">
          Cek Escrow
        </button>
      </div>
    </div>

    <!-- 4 Metric Cards (Figma 3:1256) -->
    <PageHeader
      title="Metrik Operasional Harian"
      subtitle="Ringkasan aktivitas petarung, jadwal bout, dan status escrow"
      icon="fa-solid fa-chart-line"
    />
    <section class="dash__stats grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      <StatCard
        v-for="s in stats"
        :key="s.label"
        :label="s.label"
        :value="s.value"
        :delta="s.delta"
        :tone="s.tone"
        :clickable="true"
        @click="openStatTarget(s)"
      />
    </section>

    <!-- Main Two-Column Layout -->
    <div class="dash__columns">
      <!-- Left: Antrean Verifikasi Mendesak -->
      <section class="dash__main-card card">
        <div class="card__header">
          <div>
            <h2 class="card__title">Antrean Verifikasi Mendesak</h2>
            <p class="card__subtitle muted">Laga yang membutuhkan konfirmasi jadwal dan deposit admin</p>
          </div>
          <router-link :to="{ name: 'bouts' }" class="card__link">
            Lihat Semua →
          </router-link>
        </div>

        <div class="table-responsive">
          <table class="table">
            <thead>
              <tr>
                <th>ID Bout</th>
                <th>Petarung (A vs B)</th>
                <th>Kelas & Venue</th>
                <th>Deposit Escrow</th>
                <th>Status</th>
                <th>Aksi</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="b in urgentBouts" :key="b.id">
                <td class="cell-id"><strong>{{ b.id }}</strong></td>
                <td>
                  <div class="cell-fighters">
                    <span class="fighter-name">{{ b.fighterA }}</span>
                    <span class="vs-pill">VS</span>
                    <span class="fighter-name">{{ b.fighterB }}</span>
                  </div>
                </td>
                <td>
                  <div class="cell-sub">{{ b.weight }}</div>
                  <div class="cell-venue muted">{{ b.location }}</div>
                </td>
                <td>
                  <div class="escrow-pill" :class="{ 'escrow-pill--complete': b.checkEscrowA && b.checkEscrowB }">
                    {{ b.depositTotal }}
                  </div>
                </td>
                <td>
                  <StatusBadge :status="b.status" />
                </td>
                <td>
                  <button class="btn-table-action" @click="router.push({ name: 'bouts' })">
                    Tinjau
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <!-- Right: Log Aktivitas Sistem & Quick Actions -->
      <aside class="dash__side-column">
        <!-- Live System Feed -->
        <div class="card feed-card">
          <div class="card__header">
            <h2 class="card__title">Log Aktivitas Operasional</h2>
          </div>

          <div class="feed-list">
            <button
              v-for="(log, idx) in recentLogs"
              :key="idx"
              type="button"
              class="feed-item"
              @click="openLogTarget(log)"
            >
              <div class="feed-time">{{ log.time }}</div>
              <div class="feed-text">{{ log.text }}</div>
            </button>
          </div>
        </div>

        <!-- Quick Nav Shortcuts -->
        <div class="card quick-card">
          <h2 class="card__title">Aksi Cepat Admin</h2>
          <div class="quick-grid">
            <button class="quick-btn" @click="router.push({ name: 'fighters' })">
              <span class="quick-icon">🥋</span>
              <span>Verifikasi Fighter</span>
            </button>
            <button class="quick-btn" @click="router.push({ name: 'bouts' })">
              <span class="quick-icon">🥊</span>
              <span>Setujui Bout</span>
            </button>
            <button class="quick-btn" @click="router.push({ name: 'escrow' })">
              <span class="quick-icon">💰</span>
              <span>Pencairan Escrow</span>
            </button>
            <button class="quick-btn" @click="router.push({ name: 'arbitration' })">
              <span class="quick-icon">⚖️</span>
              <span>Arbitrase Sengketa</span>
            </button>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.dash {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.dash__hero {
  background: linear-gradient(135deg, #1c1010 0%, #151515 100%);
  border: 1px solid #331919;
  border-radius: 12px;
  padding: 24px 28px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
}

.dash__tag {
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.2em;
  color: #ff4444;
  margin-bottom: 6px;
}

.dash__title {
  font-family: var(--font-display, 'Anton', sans-serif);
  font-size: 32px;
  letter-spacing: 0.04em;
  color: #ffffff;
  margin: 0 0 6px;
}

.dash__desc {
  color: #a8a8a8;
  font-size: 13.5px;
  margin: 0;
  max-width: 600px;
}

.dash__hero-actions {
  display: flex;
  gap: 12px;
  flex-shrink: 0;
}

.btn--secondary {
  background: #242424;
  border: 1px solid #3c3c3c;
  color: #f0f0f0;
}

.btn--secondary:hover {
  background: #303030;
}

.dash__stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}

.dash__columns {
  display: grid;
  grid-template-columns: 2fr 1fr;
  gap: 20px;
  align-items: start;
}

.card {
  background: #181818;
  border: 1px solid #282828;
  border-radius: 12px;
  padding: 20px;
}

.card__header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 16px;
}

.card__title {
  font-size: 16px;
  font-weight: 700;
  color: #f5f5f5;
  margin: 0;
}

.card__subtitle {
  font-size: 12px;
  color: #888888;
  margin: 4px 0 0;
}

.card__link {
  font-size: 12.5px;
  color: #ff4444;
  font-weight: 600;
  text-decoration: none;
}

.card__link:hover {
  text-decoration: underline;
}

/* Table styles */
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
  color: #888888;
  font-size: 11.5px;
  font-weight: 600;
  padding: 10px 12px;
  border-bottom: 1px solid #282828;
  text-transform: uppercase;
  letter-spacing: 0.05em;
}

.table td {
  padding: 14px 12px;
  border-bottom: 1px solid #222222;
  color: #e0e0e0;
  vertical-align: middle;
}

.cell-id {
  font-family: monospace;
  color: #ff6666;
  font-size: 12.5px;
}

.cell-fighters {
  display: flex;
  align-items: center;
  gap: 6px;
}

.fighter-name {
  font-weight: 600;
  color: #ffffff;
}

.vs-pill {
  font-size: 10px;
  font-weight: 800;
  color: #888888;
  background: #242424;
  padding: 2px 6px;
  border-radius: 4px;
}

.cell-sub {
  font-weight: 500;
}

.cell-venue {
  font-size: 11px;
  color: #888888;
}

.escrow-pill {
  display: inline-block;
  font-size: 11.5px;
  font-weight: 700;
  padding: 3px 8px;
  border-radius: 4px;
  background: #262626;
  color: #f5f5f5;
  border: 1px solid #363636;
}

.escrow-pill--complete {
  background: rgba(34, 197, 94, 0.12);
  color: #4ade80;
  border-color: rgba(34, 197, 94, 0.3);
}

.btn-table-action {
  background: #262626;
  border: 1px solid #363636;
  color: #ffffff;
  padding: 5px 12px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s ease;
}

.btn-table-action:hover {
  background: #8a0303;
  border-color: #b30000;
}

/* Side Column */
.dash__side-column {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.feed-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.feed-item {
  width: 100%;
  background: transparent;
  border: none;
  border-bottom: 1px solid #222222;
  text-align: left;
  cursor: pointer;
  padding: 6px 8px 10px;
  border-radius: 6px;
  transition: background 0.15s ease;
}

.feed-item:hover {
  background: #1e1e1e;
}

.feed-item:last-child {
  border-bottom: none;
  padding-bottom: 0;
}

.feed-time {
  font-size: 11px;
  font-weight: 700;
  color: #888888;
  margin-bottom: 2px;
}

.feed-text {
  font-size: 12.5px;
  color: #d8d8d8;
  line-height: 1.4;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10px;
  margin-top: 14px;
}

.quick-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 14px 10px;
  background: #1f1f1f;
  border: 1px solid #2e2e2e;
  border-radius: 8px;
  color: #e0e0e0;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s ease;
}

.quick-btn:hover {
  background: #2a2a2a;
  border-color: #555555;
  color: #ffffff;
}

.quick-icon {
  font-size: 20px;
}

@media (max-width: 1200px) {
  .dash__stats {
    grid-template-columns: repeat(2, 1fr);
  }
  .dash__columns {
    grid-template-columns: 1fr;
  }
}

.dash__columns > * {
  min-width: 0;
}

@media (max-width: 600px) {
  .dash__stats {
    grid-template-columns: 1fr;
  }
  .dash__hero {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
