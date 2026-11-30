import { createApp } from 'vue'
import PrimeVue from 'primevue/config'
import ToastService from 'primevue/toastservice'
import ConfirmationService from 'primevue/confirmationservice'
import Tooltip from 'primevue/tooltip'
import App from './App.vue'
import router from './router'
import { FingerLabPreset } from './theme'
import './styles/lab.css'

const app = createApp(App)

app.use(PrimeVue, {
  theme: {
    preset: FingerLabPreset,
    options: {
      darkModeSelector: '.dark-lab'
    }
  }
})
app.use(ToastService)
app.use(ConfirmationService)
app.use(router)
app.directive('tooltip', Tooltip)

app.mount('#app')
