import apiClient from '../lib/axios';
export default apiClient;
export { AxiosError } from 'axios';
export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  [key: string]: any;
}
