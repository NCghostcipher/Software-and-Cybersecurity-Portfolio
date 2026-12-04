'use strict';
document.addEventListener('DOMContentLoaded', () => {
  const toggle = document.querySelector('.nav-toggle');
  const menu = document.querySelector('#nav-menu');
  if (toggle && menu) {
    toggle.addEventListener('click', () => {
      const isOpen = toggle.getAttribute('aria-expanded') === 'true';
      toggle.setAttribute('aria-expanded', String(!isOpen));
      menu.classList.toggle('nav-open', !isOpen);
    });
  }
  document.querySelectorAll('.alert-close').forEach((button) => {
    button.addEventListener('click', () => button.closest('.alert')?.remove());
  });
  document.querySelectorAll('.delete-comment-form').forEach((form) => {
    form.addEventListener('submit', (event) => {
      if (!window.confirm('Eliminare definitivamente questo commento?')) event.preventDefault();
    });
  });
  document.querySelectorAll('.toggle-password').forEach((button) => {
    button.addEventListener('click', () => {
      const input = button.parentElement.querySelector('input');
      if (!input) return;
      input.type = input.type === 'password' ? 'text' : 'password';
      button.textContent = input.type === 'password' ? 'Mostra' : 'Nascondi';
    });
  });
});
