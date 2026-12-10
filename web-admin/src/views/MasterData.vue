<script setup>
import { ref, onMounted } from 'vue';
import DataTable from '../components/DataTable.vue';
import Modal from '../components/Modal.vue';
import { weightClasses as wcSeed, fighters as fighterSeed } from '../services/mockData.js';
import api from '../services/api.js';

const activeTab = ref('weights'); // 'weights' | 'locations' | 'fighters'

const weightClasses = ref([...wcSeed]);
const cities = [
  'Banda Aceh', 'Medan', 'Padang', 'Pekanbaru', 'Batam', 'Jambi', 'Palembang',
  'Bengkulu', 'Bandar Lampung', 'Pangkalpinang', 'Jakarta', 'Bogor', 'Depok',
  'Tangerang', 'Bekasi', 'Bandung', 'Cirebon', 'Semarang', 'Solo', 'Yogyakarta',
  'Surabaya', 'Malang', 'Denpasar', 'Mataram', 'Kupang', 'Pontianak',
  'Palangkaraya', 'Banjarmasin', 'Balikpapan', 'Samarinda', 'Tarakan',
  'Makassar', 'Palu', 'Kendari', 'Manado', 'Gorontalo', 'Ambon', 'Ternate',
  'Sorong', 'Jayapura',
];

const locations = ref([
  { id: 1, name: 'Baku Picah Neutral Octagon', city: 'Bandung', address: 'Jl. LLRE Martadinata No. 88, Citarum, Bandung', is_neutral: 'Ya (Official)' },
  { id: 2, name: 'Garuda Boxing & Combat Arena', city: 'Bandung', address: 'Jl. Asia Afrika No. 120, Bandung', is_neutral: 'Ya (Official)' },
  { id: 3, name: 'Tiger MMA Center', city: 'Jakarta', address: 'Jl. Senopati No. 45, Kebayoran Baru, Jakarta Selatan', is_neutral: 'Ya (Official)' },
  { id: 4, name: 'Surabaya Fight Dome', city: 'Surabaya', address: 'Jl. Mayjen Sungkono No. 100, Surabaya', is_neutral: 'Ya (Official)' },
  { id: 5, name: 'Balikpapan Combat Hub', city: 'Balikpapan', address: 'Jl. Jenderal Sudirman No. 52, Balikpapan', is_neutral: 'Ya (Official)' },
  { id: 6, name: 'Borneo Octagon Arena', city: 'Samarinda', address: 'Jl. Pahlawan No. 18, Samarinda', is_neutral: 'Ya (Official)' },
  { id: 7, name: 'Medan Striker Gym', city: 'Medan', address: 'Jl. Imam Bonjol No. 33, Medan', is_neutral: 'Ya (Official)' },
  { id: 8, name: 'Palembang Martial Arena', city: 'Palembang', address: 'Jl. POM IX No. 12, Palembang', is_neutral: 'Ya (Official)' },
  { id: 9, name: 'Padang Combat Club', city: 'Padang', address: 'Jl. Khatib Sulaiman No. 27, Padang', is_neutral: 'Ya (Official)' },
  { id: 10, name: 'Riau Fight Center', city: 'Pekanbaru', address: 'Jl. Jend. Sudirman No. 140, Pekanbaru', is_neutral: 'Ya (Official)' },
  { id: 11, name: 'Batam Island MMA Arena', city: 'Batam', address: 'Jl. Engku Putri No. 9, Batam Centre, Batam', is_neutral: 'Ya (Official)' },
  { id: 12, name: 'Lampung Warrior Gym', city: 'Bandar Lampung', address: 'Jl. Radin Intan No. 76, Bandar Lampung', is_neutral: 'Ya (Official)' },
  { id: 13, name: 'Mataram Jogja Combat', city: 'Yogyakarta', address: 'Jl. Magelang KM 5, Yogyakarta', is_neutral: 'Ya (Official)' },
  { id: 14, name: 'Semarang Iron Ring', city: 'Semarang', address: 'Jl. Pemuda No. 112, Semarang', is_neutral: 'Ya (Official)' },
  { id: 15, name: 'Arema Fight Camp', city: 'Malang', address: 'Jl. Soekarno-Hatta No. 40, Malang', is_neutral: 'Ya (Official)' },
  { id: 16, name: 'Dewata Fight Arena', city: 'Denpasar', address: 'Jl. Teuku Umar No. 88, Denpasar', is_neutral: 'Ya (Official)' },
  { id: 17, name: 'Lombok Combat Hall', city: 'Mataram', address: 'Jl. Pejanggik No. 21, Mataram', is_neutral: 'Ya (Official)' },
  { id: 18, name: 'Banua Fighter Arena', city: 'Banjarmasin', address: 'Jl. A. Yani KM 3,5, Banjarmasin', is_neutral: 'Ya (Official)' },
  { id: 19, name: 'Khatulistiwa MMA Gym', city: 'Pontianak', address: 'Jl. Ahmad Yani No. 65, Pontianak', is_neutral: 'Ya (Official)' },
  { id: 20, name: 'Celebes Octagon Center', city: 'Makassar', address: 'Jl. Pettarani No. 90, Makassar', is_neutral: 'Ya (Official)' },
  { id: 21, name: 'Kawanua Combat Arena', city: 'Manado', address: 'Jl. Sam Ratulangi No. 54, Manado', is_neutral: 'Ya (Official)' },
  { id: 22, name: 'Pattimura Fight Hall', city: 'Ambon', address: 'Jl. Sultan Babullah No. 15, Ambon', is_neutral: 'Ya (Official)' },
  { id: 23, name: 'Cenderawasih Combat Gym', city: 'Jayapura', address: 'Jl. Percetakan Negara No. 30, Jayapura', is_neutral: 'Ya (Official)' },
]);

const classColumns = [
  { key: 'name', label: 'Nama Kelas' },
  { key: 'maxKg', label: 'Maksimum (kg)' },
];

const locationColumns = [
  { key: 'name', label: 'Nama Gym / Sasana' },
  { key: 'city', label: 'Kota' },
  { key: 'address', label: 'Alamat' },
  { key: 'is_neutral', label: 'Status' },
];

const fighterColumns = [
  { key: 'idLabel', label: 'ID' },
  { key: 'fullName', label: 'Nama Lengkap' },
  { key: 'username', label: 'Username' },
  { key: 'email', label: 'Email' },
  { key: 'phone', label: 'No. HP' },
  { key: 'payoutInfo', label: 'Rekening / E-Wallet' },
  { key: 'city', label: 'Kota' },
  { key: 'weightInfo', label: 'Kelas & Bobot' },
  { key: 'heightInfo', label: 'Tinggi' },
  { key: 'martialArts', label: 'Bela Diri' },
  { key: 'record', label: 'Rekor' },
  { key: 'joinedAt', label: 'Terdaftar' },
  { key: 'status', label: 'Status' },
];

const fightersMaster = ref(
  fighterSeed.map((f) => ({
    idLabel: `#${f.id}`,
    fullName: f.name,
    username: `@${f.nickname}`,
    email: `${String(f.nickname || 'fighter').toLowerCase().replace(/[^a-z0-9]/g, '')}@gmail.com`,
    phone: f.phone || '-',
    payoutInfo: `DANA · ${f.phone || '-'}`,
    city: f.gym || '-',
    weightInfo: `${f.weightClass} (${f.weightKg} kg)`,
    heightInfo: '172 cm',
    martialArts: 'MMA / Boxing',
    record: f.record,
    joinedAt: f.joinedDate || '-',
    status: f.status === 'Rejected' ? 'Dibanned' : 'Aktif',
  })),
);

async function loadMasterFighters() {
  try {
    const res = await api.get('/fighters/admin-list');
    if (Array.isArray(res.data) && res.data.length > 0) {
      fightersMaster.value = res.data.map((f) => ({
        idLabel: `#${f.id}`,
        fullName: f.full_name || f.username,
        username: `@${f.username}`,
        email: f.email || '-',
        phone: f.phone || '-',
        payoutInfo: f.payout_account
          ? `${f.payout_method || 'E-Wallet'} · ${f.payout_account}`
          : '-',
        city: f.city || '-',
        weightInfo: f.weight_class
          ? `${f.weight_class} (${f.weight_kg || '-'} kg)`
          : `${f.weight_kg || '-'} kg`,
        heightInfo: f.height_cm ? `${f.height_cm} cm` : '-',
        martialArts: Array.isArray(f.martial_arts) && f.martial_arts.length > 0
          ? f.martial_arts.join(', ')
          : '-',
        record: `${f.wins ?? 0}-${f.losses ?? 0}-${f.draws ?? 0}`,
        joinedAt: f.created_at ? new Date(f.created_at).toLocaleDateString('id-ID') : '-',
        status: f.verification_status === 'Banned' ? 'Dibanned' : 'Aktif',
      }));
    }
  } catch (e) {
    console.warn('Using seeded master fighters', e);
  }
}

const showAddClass = ref(false);
const showAddLocation = ref(false);

const newClass = ref({ name: '', maxKg: '' });
const newLocation = ref({ name: '', city: 'Bandung', address: '' });

onMounted(async () => {
  try {
    const wcRes = await api.get('/master/weight-classes');
    if (wcRes.data && wcRes.data.length > 0) {
      weightClasses.value = wcRes.data;
    }
  } catch (e) {
    console.warn('Using seeded weight classes', e);
  }

  try {
    const locRes = await api.get('/master/locations');
    if (locRes.data && locRes.data.length > 0) {
      locations.value = locRes.data.map(l => ({
        ...l,
        is_neutral: l.is_neutral ? 'Ya (Official)' : 'Sasana Umum'
      }));
    }
  } catch (e) {
    console.warn('Using seeded locations', e);
  }

  await loadMasterFighters();
});

async function addClass() {
  if (!newClass.value.name) return;
  const payload = {
    id: Date.now(),
    name: newClass.value.name,
    maxKg: Number(newClass.value.maxKg) || 0,
  };
  try {
    await api.post('/master/weight-classes', payload);
  } catch (e) {
    console.warn('API error, saving locally', e);
  }
  weightClasses.value.push(payload);
  newClass.value = { name: '', maxKg: '' };
  showAddClass.value = false;
}

async function addLocation() {
  if (!newLocation.value.name) return;
  const payload = {
    id: Date.now(),
    name: newLocation.value.name,
    city: newLocation.value.city,
    address: newLocation.value.address || '-',
    is_neutral: true,
  };
  try {
    await api.post('/master/locations', payload);
  } catch (e) {
    console.warn('API error, saving locally', e);
  }
  locations.value.push({
    ...payload,
    is_neutral: 'Ya (Official)'
  });
  newLocation.value = { name: '', city: 'Bandung', address: '' };
  showAddLocation.value = false;
}
</script>

<template>
  <div>
    <!-- Navigation Tabs -->
    <div class="tabs">
      <button 
        class="tab-btn" 
        :class="{ active: activeTab === 'weights' }"
        @click="activeTab = 'weights'"
      >
        ⚖️ Kelas Pertandingan MMA (FR-022)
      </button>
      <button 
        class="tab-btn" 
        :class="{ active: activeTab === 'locations' }"
        @click="activeTab = 'locations'"
      >
        📍 Rekomendasi Gym &amp; Sasana (FR-023)
      </button>
      <button 
        class="tab-btn" 
        :class="{ active: activeTab === 'fighters' }"
        @click="activeTab = 'fighters'"
      >
        🥊 Data Petarung Lengkap ({{ fightersMaster.length }})
      </button>

      <div class="actions-right">
        <button 
          v-if="activeTab === 'weights'" 
          class="btn btn--primary" 
          @click="showAddClass = true"
        >
          + Tambah Kelas Berat
        </button>
        <button 
          v-else-if="activeTab === 'locations'" 
          class="btn btn--primary" 
          @click="showAddLocation = true"
        >
          + Tambah Rekomendasi Gym
        </button>
        <button 
          v-else 
          class="btn btn--secondary" 
          @click="loadMasterFighters()"
        >
          ↻ Segarkan Data Petarung
        </button>
      </div>
    </div>

    <!-- Tab 1: Weight Classes -->
    <div v-if="activeTab === 'weights'">
      <p class="muted intro">Master data standar kelas berat MMA resmi Baku Picah untuk validasi matchmaking.</p>
      <DataTable :columns="classColumns" :rows="weightClasses" />
    </div>

    <!-- Tab 2: Recommended Gyms -->
    <div v-else-if="activeTab === 'locations'">
      <p class="muted intro">Opsi rekomendasi gym &amp; sasana di seluruh Indonesia (sewa mandiri oleh petarung; lokasi tanding bebas di mana saja sesuai kesepakatan).</p>
      <DataTable :columns="locationColumns" :rows="locations" />
    </div>

    <!-- Tab 3: Complete Fighter Master Data -->
    <div v-else>
      <p class="muted intro">Data lengkap seluruh petarung terdaftar beserta profil fisik, kota domisili, disiplin bela diri, rekor tanding, dan status akun.</p>
      <DataTable :columns="fighterColumns" :rows="fightersMaster" />
    </div>

    <!-- Modal Tambah Kelas Berat -->
    <Modal :open="showAddClass" title="Tambah Kelas Berat Baru" @close="showAddClass = false">
      <div class="form">
        <div class="field">
          <label>Nama Kelas</label>
          <input v-model="newClass.name" placeholder="mis. Super Lightweight" />
        </div>
        <div class="field">
          <label>Batas Maksimum Bobot (kg)</label>
          <input v-model="newClass.maxKg" type="number" step="0.1" placeholder="mis. 74.5" />
        </div>
      </div>

      <template #footer>
        <button class="btn btn--ghost" @click="showAddClass = false">Batal</button>
        <button class="btn btn--primary" @click="addClass()">Simpan Kelas</button>
      </template>
    </Modal>

    <!-- Modal Tambah Rekomendasi Gym -->
    <Modal :open="showAddLocation" title="Tambah Rekomendasi Gym / Sasana" @close="showAddLocation = false">
      <div class="form">
        <div class="field">
          <label>Nama Gym / Sasana</label>
          <input v-model="newLocation.name" placeholder="mis. Baku Picah Octagon East" />
        </div>
        <div class="field">
          <label>Kota</label>
          <select v-model="newLocation.city">
            <option v-for="city in cities" :key="city" :value="city">{{ city }}</option>
          </select>
        </div>
        <div class="field">
          <label>Alamat Lengkap</label>
          <input v-model="newLocation.address" placeholder="mis. Jl. Diponegoro No. 12" />
        </div>
      </div>

      <template #footer>
        <button class="btn btn--ghost" @click="showAddLocation = false">Batal</button>
        <button class="btn btn--primary" @click="addLocation()">Simpan Arena</button>
      </template>
    </Modal>
  </div>
</template>

<style scoped>
.tabs {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
  border-bottom: 1px solid var(--border);
  padding-bottom: 12px;
}
.tab-btn {
  background: transparent;
  border: 1px solid var(--border);
  color: var(--text-muted);
  padding: 8px 16px;
  border-radius: var(--radius-sm);
  cursor: pointer;
  font-size: 13px;
  font-weight: 600;
  transition: all 0.2s ease;
}
.tab-btn.active {
  background: var(--blood-soft);
  color: var(--blood-bright);
  border-color: var(--blood-bright);
}
.actions-right {
  margin-left: auto;
}
.intro {
  margin: 0 0 16px;
  font-size: 14px;
}
.form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
</style>
