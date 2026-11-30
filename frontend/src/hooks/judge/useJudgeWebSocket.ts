import { useEffect, useRef } from 'react';
import { getUserInfo } from '@/utils/auth';
import { wsTicketApi } from '@/lib';
import type { JudgeMessage } from '@/types';

type MessageHandler = (data: JudgeMessage) => void;

export const useJudgeWebSocket = (onMessage: MessageHandler): WebSocket | null => {
  const wsRef = useRef<WebSocket | null>(null);
  const onMessageRef = useRef<MessageHandler>(onMessage);
  const { id } = getUserInfo();

  // Keep the latest onMessage handler in a ref
  useEffect(() => {
    onMessageRef.current = onMessage;
  }, [onMessage]);

  useEffect(() => {
    if (!id) return;

    // 用局部变量控制当前 effect 的生命周期
    let isCancelled = false;
    let isConnecting = false;
    let currentWs: WebSocket | null = null;
    let reconnectTimer: ReturnType<typeof setTimeout> | null = null;

    const scheduleReconnect = () => {
      if (isCancelled || reconnectTimer) return;
      reconnectTimer = setTimeout(() => {
        reconnectTimer = null;
        void connect();
      }, 3000);
    };

    const connect = async () => {
      if (isCancelled || isConnecting) return;
      isConnecting = true;

      let ticket: string;
      try {
        const res = await wsTicketApi.create();
        if (res.code !== 200 || !res.data) throw new Error(res.msg || '签发 WebSocket 凭证失败');
        ticket = res.data;
      } catch {
        isConnecting = false;
        if (!isCancelled) scheduleReconnect();
        return;
      }
      if (isCancelled) {
        isConnecting = false;
        return;
      }

      const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
      const wsUrl = `${protocol}//${window.location.host}/ws/judge?ticket=${encodeURIComponent(ticket)}`;

      const ws = new WebSocket(wsUrl);
      isConnecting = false;
      currentWs = ws;
      wsRef.current = ws;

      ws.onopen = () => {
        if (!isCancelled) {
          console.log('WebSocket 连接成功');
        }
      };

      ws.onmessage = (event: MessageEvent) => {
        if (isCancelled) return;
        try {
          const data = JSON.parse(event.data) as JudgeMessage;
          if (onMessageRef.current) {
            onMessageRef.current(data);
          }
        } catch (err) {
          console.error('WebSocket message parse error:', err);
        }
      };

      ws.onclose = () => {
        if (isCancelled) return;
        console.log('WebSocket 连接关闭');
        wsRef.current = null;
        scheduleReconnect();
      };

      ws.onerror = () => {
        if (!isCancelled) {
          ws.close();
        }
      };
    };

    void connect();

    return () => {
      isCancelled = true;
      // 清除重连定时器
      if (reconnectTimer) {
        clearTimeout(reconnectTimer);
      }
      // 关闭连接
      if (currentWs) {
        if (currentWs.readyState === WebSocket.CONNECTING || currentWs.readyState === WebSocket.OPEN) {
          currentWs.close();
        }
      }
      wsRef.current = null;
    };
  }, [id]);

  return wsRef.current;
};

