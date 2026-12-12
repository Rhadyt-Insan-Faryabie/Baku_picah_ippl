<script setup>
import { ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import Sidebar from '../components/Sidebar.vue';
import Topbar from '../components/Topbar.vue';
import Footer from '../components/Footer.vue';

const route = useRoute();
const router = useRouter();
// State pembuka/penutup sidebar: mobile pakai drawer (sidebarOpen), desktop pakai mode ringkas (sidebarCollapsed)
const sidebarOpen = ref(false);
const sidebarCollapsed = ref(false);

// Fungsi tombol hamburger (≡): di layar <= 900px buka/tutup drawer HP, di desktop kecilkan/lebarkan sidebar
function toggleSidebar() {
  if (window.innerWidth <= 900) {
    sidebarOpen.value = !sidebarOpen.value;
  } else {
    sidebarCollapsed.value = !sidebarCollapsed.value;
  }
}

// Fungsi logout: hapus token & profil admin dari localStorage lalu arahkan ke halaman Login
function logout() {
  localStorage.removeItem('bp_admin_token');
  localStorage.removeItem('bp_admin_user');
  router.push({ name: 'login' });
}

const titles = {
  dashboard: 'Ringkasan Operasional',
  fighters: 'Verifikasi Fighter',
  bouts: 'Manajemen Bout',
  escrow: 'Deposit & Escrow Ledger',
  arbitration: 'Hasil & Sengketa (Arbitrase)',
  'master-data': 'Master Data',
  moderation: 'Moderasi & Keamanan',
};
</script>

<template>
  <div class="layout flex min-h-screen">
    <!-- Komponen Navigasi Samping (Sidebar) -->
    <Sidebar
      :open="sidebarOpen"
      :collapsed="sidebarCollapsed"
      @close="sidebarOpen = false"
      @logout="logout"
    />
    <div class="layout__main flex-1 flex flex-col min-w-0">
      <!-- Komponen Navbar Atas (Topbar) -->
      <Topbar
        :title="titles[route.name] || 'BAKU PICAH CONTROL ROOM'"
        @toggle-sidebar="toggleSidebar"
        @logout="logout"
      />
      <!-- Isi Halaman Aktif (berubah sesuai rute di router/index.js) -->
      <main class="layout__content flex-1">
        <router-view />
      </main>
      <Footer />
    </div>
  </div>
</template>

<style scoped>
.layout {
  display: flex;
  min-height: 100vh;
  background: #121212;
}
.layout__main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  overflow-x: hidden;
}
.layout__content {
  padding: 24px;
  flex: 1;
  min-width: 0;
}
@media (max-width: 640px) {
  .layout__content {
    padding: 14px;
  }
}
</style>
