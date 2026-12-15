import axios from 'axios'
const service = axios.create({
    baseURL: 'http://localhost:8080', // 后端 SpringBoot 默认地址
    timeout: 30000 // 模拟投档要跑完整批次，大数据集时放宽到 30s
})
export default service