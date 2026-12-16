const money = n => 'Rp' + n.toLocaleString('id-ID')
const balance = document.querySelector('#balance')
const days = document.querySelector('#days')
function refresh() {
  document.querySelector('#total').textContent = money(+balance.value)
  document.querySelector('#left').textContent = days.value + ' hari'
  document.querySelector('output').textContent = money(Math.floor(balance.value / days.value))
}
for (const input of [balance, days]) input.addEventListener('input', refresh)
refresh()
