import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      name: 'overview',
      component: () => import('@/views/OverviewView.vue'),
      meta: { title: 'Panel del laboratorio' }
    },
    {
      path: '/datasets',
      name: 'datasets',
      component: () => import('@/views/DatasetsView.vue'),
      meta: { title: 'Datasets y muestras' }
    },
    {
      path: '/augment',
      name: 'augment',
      component: () => import('@/views/AugmentationView.vue'),
      meta: { title: 'Laboratorio de augmentación' }
    },
    {
      path: '/compare',
      name: 'compare',
      component: () => import('@/views/CompareView.vue'),
      meta: { title: 'Comparador 1:1 y minucias' }
    },
    {
      path: '/search',
      name: 'search',
      component: () => import('@/views/SearchView.vue'),
      meta: { title: 'Búsqueda 1:N' }
    },
    {
      path: '/experiments',
      name: 'experiments',
      component: () => import('@/views/ExperimentsView.vue'),
      meta: { title: 'Experimentos y benchmarks' }
    },
    {
      path: '/cicd',
      name: 'cicd',
      component: () => import('@/views/CicdView.vue'),
      meta: { title: 'Pipeline CI/CD (Simulador Mock)' }
    }
  ]
})

export default router
