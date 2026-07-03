import apiClient from './client';

export interface ActuatorHealthResponse {
  status: string;
  components?: {
    db?: { status: string; details?: any };
    redis?: { status: string; details?: any };
    rabbit?: { status: string; details?: any };
    diskSpace?: { status: string; details?: any };
    ping?: { status: string };
  };
}

export interface ActuatorMetricValue {
  name: string;
  measurements: { statistic: string; value: number }[];
}

export const metricsApi = {
  getHealth: async (): Promise<ActuatorHealthResponse> => {
    // Actuator health is exposed at /actuator/health
    const response = await apiClient.get<ActuatorHealthResponse>('/actuator/health');
    return response.data;
  },

  getMetric: async (metricName: string): Promise<number> => {
    try {
      const response = await apiClient.get<ActuatorMetricValue>(`/actuator/metrics/${metricName}`);
      if (response.data && response.data.measurements && response.data.measurements.length > 0) {
        return response.data.measurements[0].value;
      }
      return 0;
    } catch (err) {
      return 0;
    }
  }
};
