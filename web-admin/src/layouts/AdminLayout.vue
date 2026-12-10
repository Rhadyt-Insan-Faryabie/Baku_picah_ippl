<script setup>
import { ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import Sidebar from '../components/Sidebar.vue';
import Topbar from '../components/Topbar.vue';
import Footer from '../components/Footer.vue';

const route = useRoute();
const router = useRouter();
const sidebarOpen = ref(false);
const sidebarCollapsed = ref(false);

function toggleSidebar() {
  if (window.innerWidth <= 900) {
    sidebarOpen.value = !sidebarOpen.value;
  } else {
    sidebarCollapsed.value = !sidebarCollapsed.value;
  }
}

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
    <Sidebar
      :open="sidebarOpen"
      :collapsed="sidebarCollapsed"
      @close="sidebarOpen = false"
      @logout="logout"
    />
    <div class="layout__main flex-1 flex flex-col min-w-0">
      <Topbar
        :title="titles[route.name] || 'BAKU PICAH CONTROL ROOM'"
        @toggle-sidebar="toggleSidebar"
        @logout="logout"
      />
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
}
.layout__content {
  padding: 24px;
  flex: 1;
}
</style>
