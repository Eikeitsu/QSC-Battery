import { createApp } from "vue";
import { createPinia } from "pinia";
import App from "./App.vue";
import "./plugins/vant";
import router from "@/router";
import { i18n } from "@/shared/i18n";
import "@/styles/index.scss";

const app = createApp(App);
const pinia = createPinia();
app.use(pinia);
app.use(i18n);
app.use(router);
app.mount("#app");
