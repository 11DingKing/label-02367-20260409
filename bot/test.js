/**
 * Money Plugin 自动化测试脚本
 * 使用 mineflayer 模拟玩家连接并执行命令
 */
const mineflayer = require('mineflayer');

const HOST = process.env.MC_HOST || 'minecraft';
const PORT = parseInt(process.env.MC_PORT || '25565');
const RCON_HOST = process.env.RCON_HOST || 'minecraft';
const RCON_PORT = parseInt(process.env.RCON_PORT || '25575');
const RCON_PASS = process.env.RCON_PASS || 'money123';

// 简易 RCON 客户端
const net = require('net');
function rcon(command) {
  return new Promise((resolve, reject) => {
    const sock = new net.Socket();
    sock.setTimeout(5000);
    let loggedIn = false;
    let buf = Buffer.alloc(0);

    sock.connect(RCON_PORT, RCON_HOST, () => {
      // Login packet (type 3)
      sendPacket(sock, 1, 3, RCON_PASS);
    });

    sock.on('data', (data) => {
      buf = Buffer.concat([buf, data]);
      while (buf.length >= 4) {
        const size = buf.readInt32LE(0);
        if (buf.length < 4 + size) break;
        const id = buf.readInt32LE(4);
        const type = buf.readInt32LE(8);
        const body = buf.slice(12, 4 + size - 2).toString('utf8');
        buf = buf.slice(4 + size);

        if (!loggedIn) {
          if (id === -1) { reject(new Error('RCON auth failed')); sock.destroy(); return; }
          loggedIn = true;
          sendPacket(sock, 2, 2, command);
        } else {
          sock.destroy();
          resolve(body);
        }
      }
    });
    sock.on('error', reject);
    sock.on('timeout', () => { reject(new Error('RCON timeout')); sock.destroy(); });
  });
}

function sendPacket(sock, id, type, body) {
  const bodyBuf = Buffer.from(body, 'utf8');
  const size = 4 + 4 + bodyBuf.length + 2;
  const packet = Buffer.alloc(4 + size);
  packet.writeInt32LE(size, 0);
  packet.writeInt32LE(id, 4);
  packet.writeInt32LE(type, 8);
  bodyBuf.copy(packet, 12);
  packet.writeInt16LE(0, 12 + bodyBuf.length);
  sock.write(packet);
}

// 测试工具
let passed = 0, failed = 0, total = 0;

function log(msg) { console.log(`  ${msg}`); }
function section(title) { console.log(`\n${'='.repeat(50)}\n  ${title}\n${'='.repeat(50)}`); }

async function assert(name, fn) {
  total++;
  try {
    await fn();
    passed++;
    console.log(`  ✅ ${name}`);
  } catch (e) {
    failed++;
    console.log(`  ❌ ${name}: ${e.message}`);
  }
}

function stripColor(str) {
  return str.replace(/§[0-9a-fk-or]/gi, '').trim();
}

// 收集聊天消息
function collectChat(bot, timeoutMs = 3000) {
  return new Promise((resolve) => {
    const messages = [];
    const handler = (msg) => messages.push(stripColor(msg.toString()));
    bot.on('message', handler);
    setTimeout(() => {
      bot.removeListener('message', handler);
      resolve(messages);
    }, timeoutMs);
  });
}

// 发送命令并收集响应
async function sendCmd(bot, cmd, waitMs = 3000) {
  const chatPromise = collectChat(bot, waitMs);
  bot.chat(cmd);
  return await chatPromise;
}

function sleep(ms) { return new Promise(r => setTimeout(r, ms)); }

// 创建 bot
function createBot(username) {
  return new Promise((resolve, reject) => {
    const bot = mineflayer.createBot({
      host: HOST,
      port: PORT,
      username: username,
      version: '1.21.4',
      auth: 'offline',
    });
    bot.once('spawn', () => resolve(bot));
    bot.once('error', reject);
    bot.once('kicked', (reason) => reject(new Error(`Kicked: ${reason}`)));
    setTimeout(() => reject(new Error('Bot spawn timeout')), 30000);
  });
}

async function main() {
  console.log('\n🎮 Money Plugin 自动化测试');
  console.log(`   服务器: ${HOST}:${PORT}`);

  // 等待服务器完全就绪
  log('等待服务器就绪...');
  for (let i = 0; i < 30; i++) {
    try {
      const r = await rcon('list');
      if (r && r.includes('players online')) {
        log('服务器已就绪');
        break;
      }
    } catch (e) { /* retry */ }
    if (i === 29) { console.error('服务器未就绪，超时退出'); process.exit(1); }
    await sleep(5000);
  }

  // ========== 阶段 0: RCON 基础检查 ==========
  section('阶段 0: 服务器基础检查');

  await assert('RCON 连接正常', async () => {
    const r = await rcon('list');
    if (!r.includes('players online')) throw new Error('Unexpected: ' + r);
  });

  await assert('Money 插件已加载', async () => {
    const r = await rcon('plugins');
    if (!stripColor(r).includes('Money')) throw new Error('Money not found in: ' + r);
  });

  await assert('money help 命令正常', async () => {
    const r = await rcon('money help');
    const clean = stripColor(r);
    if (!clean.includes('money give') || !clean.includes('money request'))
      throw new Error('Help incomplete: ' + clean);
  });

  // ========== 阶段 1: 单玩家测试 ==========
  section('阶段 1: 单玩家测试 (Tester1)');

  log('正在连接 Tester1...');
  const bot1 = await createBot('Tester1');
  log('Tester1 已连接');
  await sleep(2000);

  // 给 OP
  await rcon('op Tester1');
  await sleep(1000);

  await assert('查看余额 - 新玩家应有 100 金币', async () => {
    const msgs = await sendCmd(bot1, '/money');
    const text = msgs.join(' ');
    if (!text.includes('100')) throw new Error('余额不是100: ' + text);
  });

  await assert('money help 显示帮助', async () => {
    const msgs = await sendCmd(bot1, '/money help');
    const text = msgs.join(' ');
    if (!text.includes('give') || !text.includes('request'))
      throw new Error('帮助信息不完整: ' + text);
  });

  await assert('opgive 给予 500 金币', async () => {
    const msgs = await sendCmd(bot1, '/money opgive Tester1 500');
    const text = msgs.join(' ');
    if (!text.includes('500')) throw new Error('给予失败: ' + text);
  });

  await assert('余额应为 600', async () => {
    const msgs = await sendCmd(bot1, '/money');
    const text = msgs.join(' ');
    if (!text.includes('600')) throw new Error('余额不是600: ' + text);
  });

  await assert('opset 设置余额为 1000', async () => {
    const msgs = await sendCmd(bot1, '/money opset Tester1 1000');
    const text = msgs.join(' ');
    if (!text.includes('1000') && !text.includes('1,000')) throw new Error('设置失败: ' + text);
  });

  await assert('opremove 扣除 200', async () => {
    const msgs = await sendCmd(bot1, '/money opremove Tester1 200');
    const text = msgs.join(' ');
    if (!text.includes('200')) throw new Error('扣除失败: ' + text);
  });

  await assert('余额应为 800', async () => {
    const msgs = await sendCmd(bot1, '/money');
    const text = msgs.join(' ');
    if (!text.includes('800')) throw new Error('余额不是800: ' + text);
  });

  await assert('opreset 重置余额', async () => {
    const msgs = await sendCmd(bot1, '/money opreset Tester1');
    const text = msgs.join(' ');
    if (text.includes('失败') || text.includes('错误'))
      throw new Error('重置失败: ' + text);
  });

  await assert('余额应回到 100', async () => {
    const msgs = await sendCmd(bot1, '/money');
    const text = msgs.join(' ');
    if (!text.includes('100')) throw new Error('余额不是100: ' + text);
  });

  // ========== 阶段 2: 双玩家测试 ==========
  section('阶段 2: 双玩家测试 (Tester1 + Tester2)');

  log('正在连接 Tester2...');
  const bot2 = await createBot('Tester2');
  log('Tester2 已连接');
  await sleep(2000);
  await rcon('op Tester2');
  await sleep(1000);

  // 先确保 Tester1 有足够余额
  await rcon('money opset Tester1 500');
  await sleep(500);

  await assert('Tester1 给 Tester2 转账 50', async () => {
    const msgs = await sendCmd(bot1, '/money give Tester2 50');
    const text = msgs.join(' ');
    if (!text.includes('50')) throw new Error('转账失败: ' + text);
  });

  await assert('Tester1 余额应为 450', async () => {
    const msgs = await sendCmd(bot1, '/money');
    const text = msgs.join(' ');
    if (!text.includes('450')) throw new Error('余额不是450: ' + text);
  });

  await assert('Tester2 余额应为 150', async () => {
    const msgs = await sendCmd(bot2, '/money');
    const text = msgs.join(' ');
    if (!text.includes('150')) throw new Error('余额不是150: ' + text);
  });

  // 索取 + 接受
  await assert('Tester1 向 Tester2 索取 30', async () => {
    const msgs = await sendCmd(bot1, '/money request Tester2 30');
    const text = msgs.join(' ');
    if (text.includes('失败') || text.includes('错误'))
      throw new Error('索取请求失败: ' + text);
  });

  await sleep(1000);

  await assert('Tester2 接受索取请求', async () => {
    const msgs = await sendCmd(bot2, '/money accept');
    const text = msgs.join(' ');
    if (text.includes('没有') || text.includes('无'))
      throw new Error('接受失败: ' + text);
  });

  await assert('Tester1 余额应为 480', async () => {
    const msgs = await sendCmd(bot1, '/money');
    const text = msgs.join(' ');
    if (!text.includes('480')) throw new Error('余额不是480: ' + text);
  });

  await assert('Tester2 余额应为 120', async () => {
    const msgs = await sendCmd(bot2, '/money');
    const text = msgs.join(' ');
    if (!text.includes('120')) throw new Error('余额不是120: ' + text);
  });

  // 索取 + 拒绝
  await assert('Tester1 向 Tester2 索取 20', async () => {
    const msgs = await sendCmd(bot1, '/money request Tester2 20');
    const text = msgs.join(' ');
    if (text.includes('失败')) throw new Error('索取请求失败: ' + text);
  });

  await sleep(1000);

  await assert('Tester2 拒绝索取请求', async () => {
    const msgs = await sendCmd(bot2, '/money refuse');
    const text = msgs.join(' ');
    if (text.includes('没有') || text.includes('无'))
      throw new Error('拒绝失败: ' + text);
  });

  await assert('拒绝后 Tester1 余额不变 (480)', async () => {
    const msgs = await sendCmd(bot1, '/money');
    const text = msgs.join(' ');
    if (!text.includes('480')) throw new Error('余额变了: ' + text);
  });

  await assert('拒绝后 Tester2 余额不变 (120)', async () => {
    const msgs = await sendCmd(bot2, '/money');
    const text = msgs.join(' ');
    if (!text.includes('120')) throw new Error('余额变了: ' + text);
  });

  // ========== 阶段 3: 异常测试 ==========
  section('阶段 3: 异常输入测试');

  await assert('转账给不存在的玩家', async () => {
    const msgs = await sendCmd(bot1, '/money give FakePlayer999 100');
    const text = msgs.join(' ');
    // 应该有错误提示
    if (text === '') throw new Error('没有任何响应');
  });

  await assert('转账负数金额', async () => {
    const msgs = await sendCmd(bot1, '/money give Tester2 -100');
    const text = msgs.join(' ');
    if (text === '') throw new Error('没有任何响应');
  });

  await assert('转账超过余额', async () => {
    const msgs = await sendCmd(bot1, '/money give Tester2 99999');
    const text = msgs.join(' ');
    if (text === '') throw new Error('没有任何响应');
  });

  await assert('没有待处理请求时 accept', async () => {
    const msgs = await sendCmd(bot1, '/money accept');
    const text = msgs.join(' ');
    if (text === '') throw new Error('没有任何响应');
  });

  await assert('没有待处理请求时 refuse', async () => {
    const msgs = await sendCmd(bot1, '/money refuse');
    const text = msgs.join(' ');
    if (text === '') throw new Error('没有任何响应');
  });

  // ========== 结果汇总 ==========
  section('测试结果');
  console.log(`  总计: ${total}  通过: ${passed}  失败: ${failed}`);
  console.log(failed === 0 ? '\n  🎉 全部测试通过!' : '\n  ⚠️  有测试未通过，请检查');

  bot1.quit();
  bot2.quit();
  await sleep(1000);
  process.exit(failed > 0 ? 1 : 0);
}

main().catch(e => {
  console.error('测试脚本异常:', e.message);
  process.exit(1);
});
