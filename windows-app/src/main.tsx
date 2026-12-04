import React from 'react';
import ReactDOM from 'react-dom/client';
import App from './App';
import './styles.css';
import './styles-ds.css';
import './styles-dschat.css';
import './styles-dssidebar.css';
import './styles-dstitlebar.css';
import './styles-brand-restore.css';
import './styles-turnnav.css';
import './styles-dsh-extras.css';
import './styles-msg-actions.css';
import './styles-dark-pages.css';
/* 深色令牌最后加载，确保优先级 */
import './styles-ds-dark.css';
import './styles-buttons-blue.css';
/* Neon Flow 深空极光玻璃 —— 叠加层，仅作用于 dark，light 保持原霜蓝 */
import './styles-neon-flow.css';

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>
);
