import { useEffect, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { connectProjectSse } from '@/lib/sseClient';

export interface LiveEventEntry {
  id: string;
  eventType: string;
  title: string;
  severity: string;
  occurredAt: string;
  incidentId?: string;
}

export function useProjectSse(projectId: string | null) {
  const queryClient = useQueryClient();
  const [status, setStatus] = useState<'connecting' | 'connected' | 'reconnecting' | 'disconnected'>('disconnected');
  const [recentEvents, setRecentEvents] = useState<LiveEventEntry[]>([]);

  useEffect(() => {
    if (!projectId) {
      setStatus('disconnected');
      setRecentEvents([]);
      return;
    }

    const disconnect = connectProjectSse({
      projectId,
      onStatusChange: setStatus,
      onEvent: (frame) => {
        if (frame.event === 'CONNECTED' || frame.event === 'HEARTBEAT') {
          return;
        }
        try {
          const parsed = JSON.parse(frame.data) as {
            eventId?: string;
            eventType?: string;
            title?: string;
            severity?: string;
            occurredAt?: string;
            incidentId?: string;
          };
          const evtType = parsed.eventType || frame.event;
          setRecentEvents((prev) => [
            {
              id: parsed.eventId || frame.id || crypto.randomUUID(),
              eventType: evtType,
              title: parsed.title || evtType,
              severity: parsed.severity || 'MEDIUM',
              occurredAt: parsed.occurredAt || new Date().toISOString(),
              incidentId: parsed.incidentId,
            },
            ...prev.slice(0, 14),
          ]);

          if (evtType.startsWith('INCIDENT_')) {
            void queryClient.invalidateQueries({ queryKey: ['incidents', projectId] });
            void queryClient.invalidateQueries({ queryKey: ['dashboard', projectId] });
          } else if (evtType.startsWith('ANALYSIS_')) {
            void queryClient.invalidateQueries({ queryKey: ['analyses', projectId] });
            void queryClient.invalidateQueries({ queryKey: ['dashboard', projectId] });
          } else if (evtType.startsWith('KNOWLEDGE_')) {
            void queryClient.invalidateQueries({ queryKey: ['knowledge', projectId] });
            void queryClient.invalidateQueries({ queryKey: ['dashboard', projectId] });
          }
          if (evtType === 'NOTIFICATION_CREATED' || evtType.startsWith('INCIDENT_') || evtType.startsWith('ANALYSIS_')) {
            void queryClient.invalidateQueries({ queryKey: ['notifications'] });
          }
        } catch {
          // Ignore malformed frame payload
        }
      },
    });

    return () => disconnect();
  }, [projectId, queryClient]);

  return { sseStatus: status, recentEvents };
}
