import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import App from './App';
import { AuthProvider } from './context/AuthContext';
import { initTheme } from './components/ThemeToggle';
import '@fontsource/inter/400.css';
import '@fontsource/inter/500.css';
import '@fontsource/inter/600.css';
import '@fontsource/inter/700.css';
import '@fontsource/inter/800.css';
import '@fontsource/space-grotesk/500.css';
import '@fontsource/space-grotesk/600.css';
import '@fontsource/space-grotesk/700.css';
import './styles/index.css';
import './styles/risk.css';
import './styles/assets.css';
import './styles/clevel.css';
import './styles/compliance.css';
import './styles/crossframework.css';
import './styles/controllibrary.css';
import './styles/evidence.css';
import './styles/internalaudits.css';
import './styles/admin.css';
import './styles/design.css';
import './styles/auth.css';
import './styles/support.css';
import './styles/demo.css';

initTheme();

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <BrowserRouter>
      <AuthProvider>
        <App />
      </AuthProvider>
    </BrowserRouter>
  </React.StrictMode>,
);
