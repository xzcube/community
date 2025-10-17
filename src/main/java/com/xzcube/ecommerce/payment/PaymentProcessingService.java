package com.xzcube.ecommerce.payment;

import org.springframework.stereotype.Service;
import java.util.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 支付处理服务 - 处理各种支付方式、退款、对账等复杂业务逻辑
 * 包含数百个函数，模拟真实支付系统的复杂性
 */
@Service
public class PaymentProcessingService {
    
    private Map<String, PaymentTransaction> transactionDatabase = new HashMap<>();
    private Map<String, PaymentMethod> paymentMethodDatabase = new HashMap<>();
    private Map<String, RefundTransaction> refundDatabase = new HashMap<>();
    private Map<String, PaymentAccount> accountDatabase = new HashMap<>();
    private Map<String, List<PaymentRecord>> userPaymentHistory = new HashMap<>();
    
    // 支付处理函数 (200+ functions)
    public PaymentResult processPayment(PaymentRequest request) {
        if (!validatePaymentRequest(request)) {
            return PaymentResult.failure("Invalid payment request");
        }
        
        PaymentMethod paymentMethod = findPaymentMethod(request.getPaymentMethodId());
        if (paymentMethod == null) {
            return PaymentResult.failure("Payment method not found");
        }
        
        if (!isPaymentMethodActive(paymentMethod)) {
            return PaymentResult.failure("Payment method is inactive");
        }
        
        if (!hasValidBalance(request.getUserId(), request.getAmount(), paymentMethod)) {
            return PaymentResult.failure("Insufficient balance");
        }
        
        // 风险检查
        RiskAssessmentResult riskResult = assessPaymentRisk(request);
        if (riskResult.isHighRisk()) {
            return PaymentResult.failure("Payment blocked due to risk assessment");
        }
        
        // 创建支付事务
        PaymentTransaction transaction = createPaymentTransaction(request, paymentMethod);
        
        // 执行支付
        PaymentProcessResult processResult = executePayment(transaction);
        if (!processResult.isSuccess()) {
            transaction.setStatus(PaymentStatus.FAILED);
            transaction.setFailureReason(processResult.getErrorMessage());
            saveTransaction(transaction);
            return PaymentResult.failure(processResult.getErrorMessage());
        }
        
        transaction.setStatus(PaymentStatus.COMPLETED);
        transaction.setCompletedAt(LocalDateTime.now());
        transaction.setExternalTransactionId(processResult.getExternalTransactionId());
        saveTransaction(transaction);
        
        // 更新用户余额
        updateUserBalance(request.getUserId(), request.getAmount().negate(), paymentMethod);
        
        // 记录支付历史
        recordPaymentHistory(request.getUserId(), transaction);
        
        // 发送支付通知
        sendPaymentNotification(transaction);
        
        return PaymentResult.success(transaction.getTransactionId(), processResult.getExternalTransactionId());
    }
    
    private boolean validatePaymentRequest(PaymentRequest request) {
        if (request == null) return false;
        if (request.getUserId() == null || request.getUserId().trim().isEmpty()) return false;
        if (request.getOrderId() == null || request.getOrderId().trim().isEmpty()) return false;
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) return false;
        if (request.getPaymentMethodId() == null) return false;
        if (request.getCurrency() == null || request.getCurrency().trim().isEmpty()) return false;
        
        // BUG INJECTION POINT 8: 金额验证逻辑错误，应该检查最大金额限制
        if (request.getAmount().compareTo(new BigDecimal("0.01")) < 0) return false; // 最小金额检查正确
        if (request.getAmount().compareTo(new BigDecimal("1000000")) < 0) return false; // 应该是 > 而不是 <
        
        return true;
    }
    
    private PaymentMethod findPaymentMethod(String paymentMethodId) {
        return paymentMethodDatabase.get(paymentMethodId);
    }
    
    private boolean isPaymentMethodActive(PaymentMethod paymentMethod) {
        return paymentMethod.getStatus() == PaymentMethodStatus.ACTIVE &&
               paymentMethod.getExpiryDate() == null || 
               paymentMethod.getExpiryDate().isAfter(LocalDateTime.now());
    }
    
    private boolean hasValidBalance(String userId, BigDecimal amount, PaymentMethod paymentMethod) {
        switch (paymentMethod.getType()) {
            case CREDIT_CARD:
                return hasValidCreditLimit(paymentMethod, amount);
            case DEBIT_CARD:
            case BANK_ACCOUNT:
                return hasValidAccountBalance(paymentMethod, amount);
            case DIGITAL_WALLET:
                return hasValidWalletBalance(userId, amount);
            case CRYPTOCURRENCY:
                return hasValidCryptoBalance(userId, amount, paymentMethod.getCurrency());
            default:
                return false;
        }
    }
    
    private boolean hasValidCreditLimit(PaymentMethod paymentMethod, BigDecimal amount) {
        BigDecimal availableCredit = paymentMethod.getCreditLimit().subtract(paymentMethod.getUsedCredit());
        return availableCredit.compareTo(amount) >= 0;
    }
    
    private boolean hasValidAccountBalance(PaymentMethod paymentMethod, BigDecimal amount) {
        PaymentAccount account = accountDatabase.get(paymentMethod.getAccountId());
        if (account == null) return false;
        
        return account.getBalance().compareTo(amount) >= 0;
    }
    
    private boolean hasValidWalletBalance(String userId, BigDecimal amount) {
        PaymentAccount wallet = findUserWallet(userId);
        if (wallet == null) return false;
        
        return wallet.getBalance().compareTo(amount) >= 0;
    }
    
    private boolean hasValidCryptoBalance(String userId, BigDecimal amount, String currency) {
        PaymentAccount cryptoAccount = findUserCryptoAccount(userId, currency);
        if (cryptoAccount == null) return false;
        
        // 需要考虑加密货币汇率转换
        BigDecimal convertedAmount = convertCryptoAmount(amount, currency);
        return cryptoAccount.getBalance().compareTo(convertedAmount) >= 0;
    }
    
    private PaymentAccount findUserWallet(String userId) {
        return accountDatabase.values().stream()
            .filter(account -> account.getUserId().equals(userId))
            .filter(account -> account.getType() == AccountType.DIGITAL_WALLET)
            .findFirst()
            .orElse(null);
    }
    
    private PaymentAccount findUserCryptoAccount(String userId, String currency) {
        return accountDatabase.values().stream()
            .filter(account -> account.getUserId().equals(userId))
            .filter(account -> account.getType() == AccountType.CRYPTOCURRENCY)
            .filter(account -> account.getCurrency().equals(currency))
            .findFirst()
            .orElse(null);
    }
    
    private BigDecimal convertCryptoAmount(BigDecimal amount, String currency) {
        // 模拟加密货币汇率转换
        Map<String, BigDecimal> rates = getCryptoExchangeRates();
        BigDecimal rate = rates.getOrDefault(currency, BigDecimal.ONE);
        return amount.divide(rate, 8, RoundingMode.HALF_UP);
    }
    
    private Map<String, BigDecimal> getCryptoExchangeRates() {
        Map<String, BigDecimal> rates = new HashMap<>();
        rates.put("BTC", new BigDecimal("45000.00"));
        rates.put("ETH", new BigDecimal("3000.00"));
        rates.put("USDT", new BigDecimal("1.00"));
        return rates;
    }
    
    // 风险评估函数 (100+ functions)
    private RiskAssessmentResult assessPaymentRisk(PaymentRequest request) {
        RiskAssessmentResult result = new RiskAssessmentResult();
        
        double riskScore = 0.0;
        List<String> riskFactors = new ArrayList<>();
        
        // 金额风险评估
        riskScore += assessAmountRisk(request.getAmount(), riskFactors);
        
        // 用户行为风险评估
        riskScore += assessUserBehaviorRisk(request.getUserId(), riskFactors);
        
        // 支付方式风险评估
        riskScore += assessPaymentMethodRisk(request.getPaymentMethodId(), riskFactors);
        
        // 地理位置风险评估
        riskScore += assessGeographicRisk(request.getIpAddress(), riskFactors);
        
        // 时间模式风险评估
        riskScore += assessTimePatternRisk(request.getUserId(), riskFactors);
        
        // 设备指纹风险评估
        riskScore += assessDeviceRisk(request.getDeviceFingerprint(), riskFactors);
        
        result.setRiskScore(riskScore);
        result.setRiskFactors(riskFactors);
        result.setRiskLevel(determineRiskLevel(riskScore));
        
        return result;
    }
    
    private double assessAmountRisk(BigDecimal amount, List<String> riskFactors) {
        double risk = 0.0;
        
        // 大额交易风险
        if (amount.compareTo(new BigDecimal("10000")) > 0) {
            risk += 0.3;
            riskFactors.add("Large amount transaction");
        }
        
        // 异常金额模式
        if (isRoundAmount(amount)) {
            risk += 0.1;
            riskFactors.add("Round amount pattern");
        }
        
        return risk;
    }
    
    private boolean isRoundAmount(BigDecimal amount) {
        return amount.remainder(new BigDecimal("100")).compareTo(BigDecimal.ZERO) == 0;
    }
    
    private double assessUserBehaviorRisk(String userId, List<String> riskFactors) {
        double risk = 0.0;
        
        // 新用户风险
        if (isNewUser(userId)) {
            risk += 0.2;
            riskFactors.add("New user");
        }
        
        // 频繁支付风险
        if (hasFrequentPayments(userId)) {
            risk += 0.3;
            riskFactors.add("Frequent payments");
        }
        
        // 支付失败历史
        if (hasHighFailureRate(userId)) {
            risk += 0.4;
            riskFactors.add("High payment failure rate");
        }
        
        return risk;
    }
    
    private boolean isNewUser(String userId) {
        List<PaymentRecord> history = userPaymentHistory.get(userId);
        return history == null || history.isEmpty();
    }
    
    private boolean hasFrequentPayments(String userId) {
        List<PaymentRecord> history = userPaymentHistory.get(userId);
        if (history == null) return false;
        
        LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
        long recentPayments = history.stream()
            .filter(record -> record.getCreatedAt().isAfter(oneHourAgo))
            .count();
        
        return recentPayments > 10;
    }
    
    private boolean hasHighFailureRate(String userId) {
        List<PaymentRecord> history = userPaymentHistory.get(userId);
        if (history == null || history.size() < 5) return false;
        
        long failedPayments = history.stream()
            .filter(record -> record.getStatus() == PaymentStatus.FAILED)
            .count();
        
        double failureRate = (double) failedPayments / history.size();
        return failureRate > 0.3;
    }
    
    private double assessPaymentMethodRisk(String paymentMethodId, List<String> riskFactors) {
        PaymentMethod method = paymentMethodDatabase.get(paymentMethodId);
        if (method == null) return 1.0;
        
        double risk = 0.0;
        
        // 新支付方式风险
        if (isNewPaymentMethod(method)) {
            risk += 0.2;
            riskFactors.add("New payment method");
        }
        
        // 支付方式类型风险
        switch (method.getType()) {
            case CRYPTOCURRENCY:
                risk += 0.3;
                riskFactors.add("Cryptocurrency payment");
                break;
            case PREPAID_CARD:
                risk += 0.2;
                riskFactors.add("Prepaid card payment");
                break;
        }
        
        return risk;
    }
    
    private boolean isNewPaymentMethod(PaymentMethod method) {
        return method.getCreatedAt().isAfter(LocalDateTime.now().minusDays(7));
    }
    
    private double assessGeographicRisk(String ipAddress, List<String> riskFactors) {
        if (ipAddress == null) return 0.1;
        
        double risk = 0.0;
        String country = getCountryFromIP(ipAddress);
        
        if (isHighRiskCountry(country)) {
            risk += 0.5;
            riskFactors.add("High-risk country: " + country);
        }
        
        if (isVPNOrProxy(ipAddress)) {
            risk += 0.3;
            riskFactors.add("VPN/Proxy detected");
        }
        
        return risk;
    }
    
    private String getCountryFromIP(String ipAddress) {
        // 模拟IP地理位置查询
        if (ipAddress.startsWith("192.168")) return "CN";
        if (ipAddress.startsWith("10.0")) return "US";
        return "UNKNOWN";
    }
    
    private boolean isHighRiskCountry(String country) {
        String[] highRiskCountries = {"XX", "YY", "ZZ"}; // 示例高风险国家代码
        return Arrays.asList(highRiskCountries).contains(country);
    }
    
    private boolean isVPNOrProxy(String ipAddress) {
        // 简化的VPN/代理检测
        return ipAddress.contains("vpn") || ipAddress.contains("proxy");
    }
    
    private double assessTimePatternRisk(String userId, List<String> riskFactors) {
        double risk = 0.0;
        LocalDateTime now = LocalDateTime.now();
        
        // 深夜交易风险
        if (now.getHour() < 6 || now.getHour() > 23) {
            risk += 0.1;
            riskFactors.add("Late night transaction");
        }
        
        // 异常时间模式
        if (hasAbnormalTimePattern(userId)) {
            risk += 0.2;
            riskFactors.add("Abnormal time pattern");
        }
        
        return risk;
    }
    
    private boolean hasAbnormalTimePattern(String userId) {
        // 检查用户是否在异常时间进行交易
        List<PaymentRecord> history = userPaymentHistory.get(userId);
        if (history == null || history.size() < 3) return false;
        
        // 简化的异常模式检测
        return history.stream()
            .anyMatch(record -> record.getCreatedAt().getHour() < 3);
    }
    
    private double assessDeviceRisk(String deviceFingerprint, List<String> riskFactors) {
        if (deviceFingerprint == null) return 0.1;
        
        double risk = 0.0;
        
        if (isKnownMaliciousDevice(deviceFingerprint)) {
            risk += 0.8;
            riskFactors.add("Known malicious device");
        }
        
        if (isEmulatedDevice(deviceFingerprint)) {
            risk += 0.4;
            riskFactors.add("Emulated device detected");
        }
        
        return risk;
    }
    
    private boolean isKnownMaliciousDevice(String deviceFingerprint) {
        // 检查设备指纹是否在恶意设备黑名单中
        return deviceFingerprint.contains("malicious");
    }
    
    private boolean isEmulatedDevice(String deviceFingerprint) {
        // 检查是否为模拟器设备
        return deviceFingerprint.contains("emulator") || deviceFingerprint.contains("simulator");
    }
    
    private RiskLevel determineRiskLevel(double riskScore) {
        if (riskScore >= 0.8) return RiskLevel.HIGH;
        if (riskScore >= 0.5) return RiskLevel.MEDIUM;
        if (riskScore >= 0.2) return RiskLevel.LOW;
        return RiskLevel.MINIMAL;
    }
    
    // 支付执行函数 (80+ functions)
    private PaymentTransaction createPaymentTransaction(PaymentRequest request, PaymentMethod paymentMethod) {
        PaymentTransaction transaction = new PaymentTransaction();
        transaction.setTransactionId(generateTransactionId());
        transaction.setUserId(request.getUserId());
        transaction.setOrderId(request.getOrderId());
        transaction.setAmount(request.getAmount());
        transaction.setCurrency(request.getCurrency());
        transaction.setPaymentMethodId(request.getPaymentMethodId());
        transaction.setPaymentMethodType(paymentMethod.getType());
        transaction.setStatus(PaymentStatus.PROCESSING);
        transaction.setCreatedAt(LocalDateTime.now());
        transaction.setDescription(request.getDescription());
        transaction.setMerchantId(request.getMerchantId());
        
        return transaction;
    }
    
    private String generateTransactionId() {
        return "TXN_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 100000);
    }
    
    private PaymentProcessResult executePayment(PaymentTransaction transaction) {
        try {
            switch (transaction.getPaymentMethodType()) {
                case CREDIT_CARD:
                    return processCreditCardPayment(transaction);
                case DEBIT_CARD:
                    return processDebitCardPayment(transaction);
                case BANK_ACCOUNT:
                    return processBankTransfer(transaction);
                case DIGITAL_WALLET:
                    return processWalletPayment(transaction);
                case CRYPTOCURRENCY:
                    return processCryptoPayment(transaction);
                case PREPAID_CARD:
                    return processPrepaidCardPayment(transaction);
                default:
                    return PaymentProcessResult.failure("Unsupported payment method");
            }
        } catch (Exception e) {
            return PaymentProcessResult.failure("Payment processing error: " + e.getMessage());
        }
    }
    
    private PaymentProcessResult processCreditCardPayment(PaymentTransaction transaction) {
        // 模拟信用卡支付处理
        PaymentMethod paymentMethod = paymentMethodDatabase.get(transaction.getPaymentMethodId());
        
        // 验证信用卡信息
        if (!validateCreditCard(paymentMethod)) {
            return PaymentProcessResult.failure("Invalid credit card");
        }
        
        // 检查信用额度
        if (!checkCreditLimit(paymentMethod, transaction.getAmount())) {
            return PaymentProcessResult.failure("Credit limit exceeded");
        }
        
        // 调用第三方支付网关
        String externalTxnId = callPaymentGateway(transaction);
        if (externalTxnId == null) {
            return PaymentProcessResult.failure("Payment gateway error");
        }
        
        // 更新信用卡使用额度
        updateCreditCardUsage(paymentMethod, transaction.getAmount());
        
        return PaymentProcessResult.success(externalTxnId);
    }
    
    private boolean validateCreditCard(PaymentMethod paymentMethod) {
        if (paymentMethod.getCardNumber() == null || paymentMethod.getCardNumber().length() < 13) {
            return false;
        }
        
        if (paymentMethod.getExpiryDate() != null && 
            paymentMethod.getExpiryDate().isBefore(LocalDateTime.now())) {
            return false;
        }
        
        // BUG INJECTION POINT 9: CVV验证逻辑错误，应该检查CVV不为空且长度正确
        if (paymentMethod.getCvv() != null && paymentMethod.getCvv().length() == 3) {
            return false; // 应该返回true，CVV正确时应该通过验证
        }
        
        return true;
    }
    
    private boolean checkCreditLimit(PaymentMethod paymentMethod, BigDecimal amount) {
        BigDecimal availableCredit = paymentMethod.getCreditLimit().subtract(paymentMethod.getUsedCredit());
        return availableCredit.compareTo(amount) >= 0;
    }
    
    private String callPaymentGateway(PaymentTransaction transaction) {
        // 模拟调用第三方支付网关
        if (Math.random() > 0.95) { // 5%的失败率
            return null;
        }
        return "EXT_" + System.currentTimeMillis();
    }
    
    private void updateCreditCardUsage(PaymentMethod paymentMethod, BigDecimal amount) {
        BigDecimal newUsedCredit = paymentMethod.getUsedCredit().add(amount);
        paymentMethod.setUsedCredit(newUsedCredit);
        paymentMethod.setLastUsedAt(LocalDateTime.now());
    }
    
    private PaymentProcessResult processDebitCardPayment(PaymentTransaction transaction) {
        PaymentMethod paymentMethod = paymentMethodDatabase.get(transaction.getPaymentMethodId());
        PaymentAccount account = accountDatabase.get(paymentMethod.getAccountId());
        
        if (account == null) {
            return PaymentProcessResult.failure("Account not found");
        }
        
        if (account.getBalance().compareTo(transaction.getAmount()) < 0) {
            return PaymentProcessResult.failure("Insufficient funds");
        }
        
        // 扣除账户余额
        account.setBalance(account.getBalance().subtract(transaction.getAmount()));
        account.setLastTransactionAt(LocalDateTime.now());
        
        String externalTxnId = callPaymentGateway(transaction);
        if (externalTxnId == null) {
            // 回滚余额
            account.setBalance(account.getBalance().add(transaction.getAmount()));
            return PaymentProcessResult.failure("Payment gateway error");
        }
        
        return PaymentProcessResult.success(externalTxnId);
    }
    
    private PaymentProcessResult processBankTransfer(PaymentTransaction transaction) {
        // 模拟银行转账处理
        PaymentMethod paymentMethod = paymentMethodDatabase.get(transaction.getPaymentMethodId());
        
        if (!validateBankAccount(paymentMethod)) {
            return PaymentProcessResult.failure("Invalid bank account");
        }
        
        // 银行转账通常需要更长时间处理
        String externalTxnId = initiateBankTransfer(transaction);
        if (externalTxnId == null) {
            return PaymentProcessResult.failure("Bank transfer initiation failed");
        }
        
        return PaymentProcessResult.success(externalTxnId);
    }
    
    private boolean validateBankAccount(PaymentMethod paymentMethod) {
        return paymentMethod.getAccountNumber() != null && 
               paymentMethod.getRoutingNumber() != null &&
               paymentMethod.getAccountNumber().length() >= 8;
    }
    
    private String initiateBankTransfer(PaymentTransaction transaction) {
        // 模拟银行转账初始化
        if (Math.random() > 0.98) { // 2%的失败率
            return null;
        }
        return "BANK_" + System.currentTimeMillis();
    }
    
    private PaymentProcessResult processWalletPayment(PaymentTransaction transaction) {
        PaymentAccount wallet = findUserWallet(transaction.getUserId());
        if (wallet == null) {
            return PaymentProcessResult.failure("Wallet not found");
        }
        
        if (wallet.getBalance().compareTo(transaction.getAmount()) < 0) {
            return PaymentProcessResult.failure("Insufficient wallet balance");
        }
        
        // 扣除钱包余额
        wallet.setBalance(wallet.getBalance().subtract(transaction.getAmount()));
        wallet.setLastTransactionAt(LocalDateTime.now());
        
        return PaymentProcessResult.success("WALLET_" + System.currentTimeMillis());
    }
    
    private PaymentProcessResult processCryptoPayment(PaymentTransaction transaction) {
        PaymentMethod paymentMethod = paymentMethodDatabase.get(transaction.getPaymentMethodId());
        PaymentAccount cryptoAccount = findUserCryptoAccount(transaction.getUserId(), 
                                                           paymentMethod.getCurrency());
        
        if (cryptoAccount == null) {
            return PaymentProcessResult.failure("Crypto account not found");
        }
        
        BigDecimal cryptoAmount = convertCryptoAmount(transaction.getAmount(), paymentMethod.getCurrency());
        
        if (cryptoAccount.getBalance().compareTo(cryptoAmount) < 0) {
            return PaymentProcessResult.failure("Insufficient crypto balance");
        }
        
        // 扣除加密货币余额
        cryptoAccount.setBalance(cryptoAccount.getBalance().subtract(cryptoAmount));
        cryptoAccount.setLastTransactionAt(LocalDateTime.now());
        
        // 模拟区块链交易
        String blockchainTxnId = submitBlockchainTransaction(transaction, cryptoAmount);
        if (blockchainTxnId == null) {
            // 回滚余额
            cryptoAccount.setBalance(cryptoAccount.getBalance().add(cryptoAmount));
            return PaymentProcessResult.failure("Blockchain transaction failed");
        }
        
        return PaymentProcessResult.success(blockchainTxnId);
    }
    
    private String submitBlockchainTransaction(PaymentTransaction transaction, BigDecimal cryptoAmount) {
        // 模拟区块链交易提交
        if (Math.random() > 0.97) { // 3%的失败率
            return null;
        }
        return "BLOCKCHAIN_" + System.currentTimeMillis();
    }
    
    private PaymentProcessResult processPrepaidCardPayment(PaymentTransaction transaction) {
        PaymentMethod paymentMethod = paymentMethodDatabase.get(transaction.getPaymentMethodId());
        
        if (paymentMethod.getBalance().compareTo(transaction.getAmount()) < 0) {
            return PaymentProcessResult.failure("Insufficient prepaid card balance");
        }
        
        // 扣除预付卡余额
        paymentMethod.setBalance(paymentMethod.getBalance().subtract(transaction.getAmount()));
        paymentMethod.setLastUsedAt(LocalDateTime.now());
        
        return PaymentProcessResult.success("PREPAID_" + System.currentTimeMillis());
    }
    
    // 退款处理函数 (120+ functions)
    public RefundResult processRefund(RefundRequest request) {
        if (!validateRefundRequest(request)) {
            return RefundResult.failure("Invalid refund request");
        }
        
        PaymentTransaction originalTransaction = findTransaction(request.getOriginalTransactionId());
        if (originalTransaction == null) {
            return RefundResult.failure("Original transaction not found");
        }
        
        if (!canRefund(originalTransaction, request.getAmount())) {
            return RefundResult.failure("Refund not allowed");
        }
        
        RefundTransaction refund = createRefundTransaction(request, originalTransaction);
        
        RefundProcessResult processResult = executeRefund(refund);
        if (!processResult.isSuccess()) {
            refund.setStatus(RefundStatus.FAILED);
            refund.setFailureReason(processResult.getErrorMessage());
            saveRefund(refund);
            return RefundResult.failure(processResult.getErrorMessage());
        }
        
        refund.setStatus(RefundStatus.COMPLETED);
        refund.setCompletedAt(LocalDateTime.now());
        refund.setExternalRefundId(processResult.getExternalRefundId());
        saveRefund(refund);
        
        // 更新原始交易状态
        updateOriginalTransactionForRefund(originalTransaction, request.getAmount());
        
        // 退还用户余额
        refundUserBalance(originalTransaction.getUserId(), request.getAmount(), originalTransaction);
        
        // 发送退款通知
        sendRefundNotification(refund);
        
        return RefundResult.success(refund.getRefundId(), processResult.getExternalRefundId());
    }
    
    private boolean validateRefundRequest(RefundRequest request) {
        if (request == null) return false;
        if (request.getOriginalTransactionId() == null) return false;
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) return false;
        if (request.getReason() == null || request.getReason().trim().isEmpty()) return false;
        
        return true;
    }
    
    private PaymentTransaction findTransaction(String transactionId) {
        return transactionDatabase.get(transactionId);
    }
    
    private boolean canRefund(PaymentTransaction transaction, BigDecimal refundAmount) {
        if (transaction.getStatus() != PaymentStatus.COMPLETED) return false;
        
        // 检查退款时间限制
        if (isRefundTimeExpired(transaction)) return false;
        
        // 检查退款金额
        BigDecimal totalRefunded = getTotalRefundedAmount(transaction.getTransactionId());
        BigDecimal maxRefundable = transaction.getAmount().subtract(totalRefunded);
        
        return refundAmount.compareTo(maxRefundable) <= 0;
    }
    
    private boolean isRefundTimeExpired(PaymentTransaction transaction) {
        // 一般支付后180天内可以退款
        LocalDateTime refundDeadline = transaction.getCompletedAt().plusDays(180);
        return LocalDateTime.now().isAfter(refundDeadline);
    }
    
    private BigDecimal getTotalRefundedAmount(String transactionId) {
        return refundDatabase.values().stream()
            .filter(refund -> refund.getOriginalTransactionId().equals(transactionId))
            .filter(refund -> refund.getStatus() == RefundStatus.COMPLETED)
            .map(RefundTransaction::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    
    private RefundTransaction createRefundTransaction(RefundRequest request, PaymentTransaction originalTransaction) {
        RefundTransaction refund = new RefundTransaction();
        refund.setRefundId(generateRefundId());
        refund.setOriginalTransactionId(request.getOriginalTransactionId());
        refund.setUserId(originalTransaction.getUserId());
        refund.setAmount(request.getAmount());
        refund.setCurrency(originalTransaction.getCurrency());
        refund.setReason(request.getReason());
        refund.setStatus(RefundStatus.PROCESSING);
        refund.setCreatedAt(LocalDateTime.now());
        refund.setRequestedBy(request.getRequestedBy());
        
        return refund;
    }
    
    private String generateRefundId() {
        return "REFUND_" + System.currentTimeMillis() + "_" + (int)(Math.random() * 10000);
    }
    
    private RefundProcessResult executeRefund(RefundTransaction refund) {
        PaymentTransaction originalTransaction = findTransaction(refund.getOriginalTransactionId());
        
        try {
            switch (originalTransaction.getPaymentMethodType()) {
                case CREDIT_CARD:
                    return processCreditCardRefund(refund, originalTransaction);
                case DEBIT_CARD:
                    return processDebitCardRefund(refund, originalTransaction);
                case BANK_ACCOUNT:
                    return processBankTransferRefund(refund, originalTransaction);
                case DIGITAL_WALLET:
                    return processWalletRefund(refund, originalTransaction);
                case CRYPTOCURRENCY:
                    return processCryptoRefund(refund, originalTransaction);
                case PREPAID_CARD:
                    return processPrepaidCardRefund(refund, originalTransaction);
                default:
                    return RefundProcessResult.failure("Unsupported refund method");
            }
        } catch (Exception e) {
            return RefundProcessResult.failure("Refund processing error: " + e.getMessage());
        }
    }
    
    private RefundProcessResult processCreditCardRefund(RefundTransaction refund, PaymentTransaction originalTransaction) {
        PaymentMethod paymentMethod = paymentMethodDatabase.get(originalTransaction.getPaymentMethodId());
        
        // 调用支付网关退款接口
        String externalRefundId = callRefundGateway(refund, originalTransaction);
        if (externalRefundId == null) {
            return RefundProcessResult.failure("Gateway refund failed");
        }
        
        // 恢复信用卡额度
        restoreCreditCardLimit(paymentMethod, refund.getAmount());
        
        return RefundProcessResult.success(externalRefundId);
    }
    
    private String callRefundGateway(RefundTransaction refund, PaymentTransaction originalTransaction) {
        // 模拟调用退款网关
        if (Math.random() > 0.97) { // 3%的失败率
            return null;
        }
        return "REFUND_EXT_" + System.currentTimeMillis();
    }
    
    private void restoreCreditCardLimit(PaymentMethod paymentMethod, BigDecimal amount) {
        BigDecimal newUsedCredit = paymentMethod.getUsedCredit().subtract(amount);
        paymentMethod.setUsedCredit(newUsedCredit.max(BigDecimal.ZERO));
    }
    
    private RefundProcessResult processDebitCardRefund(RefundTransaction refund, PaymentTransaction originalTransaction) {
        PaymentMethod paymentMethod = paymentMethodDatabase.get(originalTransaction.getPaymentMethodId());
        PaymentAccount account = accountDatabase.get(paymentMethod.getAccountId());
        
        if (account == null) {
            return RefundProcessResult.failure("Account not found for refund");
        }
        
        // 退款到原账户
        account.setBalance(account.getBalance().add(refund.getAmount()));
        account.setLastTransactionAt(LocalDateTime.now());
        
        String externalRefundId = callRefundGateway(refund, originalTransaction);
        if (externalRefundId == null) {
            // 回滚余额
            account.setBalance(account.getBalance().subtract(refund.getAmount()));
            return RefundProcessResult.failure("Gateway refund failed");
        }
        
        return RefundProcessResult.success(externalRefundId);
    }
    
    private RefundProcessResult processBankTransferRefund(RefundTransaction refund, PaymentTransaction originalTransaction) {
        // 银行转账退款
        String externalRefundId = initiateBankRefund(refund, originalTransaction);
        if (externalRefundId == null) {
            return RefundProcessResult.failure("Bank refund initiation failed");
        }
        
        return RefundProcessResult.success(externalRefundId);
    }
    
    private String initiateBankRefund(RefundTransaction refund, PaymentTransaction originalTransaction) {
        // 模拟银行退款初始化
        if (Math.random() > 0.98) { // 2%的失败率
            return null;
        }
        return "BANK_REFUND_" + System.currentTimeMillis();
    }
    
    private RefundProcessResult processWalletRefund(RefundTransaction refund, PaymentTransaction originalTransaction) {
        PaymentAccount wallet = findUserWallet(originalTransaction.getUserId());
        if (wallet == null) {
            return RefundProcessResult.failure("Wallet not found for refund");
        }
        
        // 退款到钱包
        wallet.setBalance(wallet.getBalance().add(refund.getAmount()));
        wallet.setLastTransactionAt(LocalDateTime.now());
        
        return RefundProcessResult.success("WALLET_REFUND_" + System.currentTimeMillis());
    }
    
    private RefundProcessResult processCryptoRefund(RefundTransaction refund, PaymentTransaction originalTransaction) {
        PaymentMethod paymentMethod = paymentMethodDatabase.get(originalTransaction.getPaymentMethodId());
        PaymentAccount cryptoAccount = findUserCryptoAccount(originalTransaction.getUserId(), 
                                                           paymentMethod.getCurrency());
        
        if (cryptoAccount == null) {
            return RefundProcessResult.failure("Crypto account not found for refund");
        }
        
        BigDecimal cryptoAmount = convertCryptoAmount(refund.getAmount(), paymentMethod.getCurrency());
        
        // 退还加密货币
        cryptoAccount.setBalance(cryptoAccount.getBalance().add(cryptoAmount));
        cryptoAccount.setLastTransactionAt(LocalDateTime.now());
        
        // 模拟区块链退款交易
        String blockchainRefundId = submitBlockchainRefund(refund, cryptoAmount);
        if (blockchainRefundId == null) {
            // 回滚余额
            cryptoAccount.setBalance(cryptoAccount.getBalance().subtract(cryptoAmount));
            return RefundProcessResult.failure("Blockchain refund failed");
        }
        
        return RefundProcessResult.success(blockchainRefundId);
    }
    
    private String submitBlockchainRefund(RefundTransaction refund, BigDecimal cryptoAmount) {
        // 模拟区块链退款交易
        if (Math.random() > 0.97) { // 3%的失败率
            return null;
        }
        return "BLOCKCHAIN_REFUND_" + System.currentTimeMillis();
    }
    
    private RefundProcessResult processPrepaidCardRefund(RefundTransaction refund, PaymentTransaction originalTransaction) {
        // 预付卡退款通常退到钱包或其他账户
        PaymentAccount wallet = findUserWallet(originalTransaction.getUserId());
        if (wallet == null) {
            return RefundProcessResult.failure("No refund destination found");
        }
        
        wallet.setBalance(wallet.getBalance().add(refund.getAmount()));
        wallet.setLastTransactionAt(LocalDateTime.now());
        
        return RefundProcessResult.success("PREPAID_REFUND_" + System.currentTimeMillis());
    }
    
    // 对账和结算函数 (100+ functions)
    public ReconciliationResult performDailyReconciliation(LocalDateTime date) {
        ReconciliationResult result = new ReconciliationResult();
        result.setReconciliationDate(date);
        
        // 获取当日所有交易
        List<PaymentTransaction> dailyTransactions = getDailyTransactions(date);
        List<RefundTransaction> dailyRefunds = getDailyRefunds(date);
        
        // 计算总金额
        BigDecimal totalPayments = calculateTotalPayments(dailyTransactions);
        BigDecimal totalRefunds = calculateTotalRefunds(dailyRefunds);
        BigDecimal netAmount = totalPayments.subtract(totalRefunds);
        
        result.setTotalTransactions(dailyTransactions.size());
        result.setTotalRefunds(dailyRefunds.size());
        result.setTotalPaymentAmount(totalPayments);
        result.setTotalRefundAmount(totalRefunds);
        result.setNetAmount(netAmount);
        
        // 按支付方式分组统计
        Map<PaymentMethodType, ReconciliationSummary> summaryByMethod = 
            calculateSummaryByPaymentMethod(dailyTransactions, dailyRefunds);
        result.setSummaryByMethod(summaryByMethod);
        
        // 检查差异
        List<ReconciliationDiscrepancy> discrepancies = findReconciliationDiscrepancies(dailyTransactions);
        result.setDiscrepancies(discrepancies);
        
        // BUG INJECTION POINT 10: 对账状态判断错误，有差异时应该标记为失败
        if (discrepancies.isEmpty()) {
            result.setStatus(ReconciliationStatus.FAILED); // 应该是SUCCESS
        } else {
            result.setStatus(ReconciliationStatus.SUCCESS); // 应该是FAILED
        }
        
        return result;
    }
    
    private List<PaymentTransaction> getDailyTransactions(LocalDateTime date) {
        LocalDateTime startOfDay = date.toLocalDate().atStartOfDay();
        LocalDateTime endOfDay = startOfDay.plusDays(1).minusNanos(1);
        
        return transactionDatabase.values().stream()
            .filter(txn -> txn.getCreatedAt().isAfter(startOfDay) && 
                          txn.getCreatedAt().isBefore(endOfDay))
            .filter(txn -> txn.getStatus() == PaymentStatus.COMPLETED)
            .collect(java.util.stream.Collectors.toList());
    }
    
    private List<RefundTransaction> getDailyRefunds(LocalDateTime date) {
        LocalDateTime startOfDay = date.toLocalDate().atStartOfDay();
        LocalDateTime endOfDay = startOfDay.plusDays(1).minusNanos(1);
        
        return refundDatabase.values().stream()
            .filter(refund -> refund.getCreatedAt().isAfter(startOfDay) && 
                             refund.getCreatedAt().isBefore(endOfDay))
            .filter(refund -> refund.getStatus() == RefundStatus.COMPLETED)
            .collect(java.util.stream.Collectors.toList());
    }
    
    private BigDecimal calculateTotalPayments(List<PaymentTransaction> transactions) {
        return transactions.stream()
            .map(PaymentTransaction::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    
    private BigDecimal calculateTotalRefunds(List<RefundTransaction> refunds) {
        return refunds.stream()
            .map(RefundTransaction::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    
    private Map<PaymentMethodType, ReconciliationSummary> calculateSummaryByPaymentMethod(
            List<PaymentTransaction> transactions, List<RefundTransaction> refunds) {
        
        Map<PaymentMethodType, ReconciliationSummary> summaries = new HashMap<>();
        
        // 按支付方式分组计算
        for (PaymentTransaction txn : transactions) {
            PaymentMethodType type = txn.getPaymentMethodType();
            ReconciliationSummary summary = summaries.getOrDefault(type, new ReconciliationSummary());
            summary.setPaymentMethodType(type);
            summary.setTransactionCount(summary.getTransactionCount() + 1);
            summary.setTotalAmount(summary.getTotalAmount().add(txn.getAmount()));
            summaries.put(type, summary);
        }
        
        // 添加退款统计
        for (RefundTransaction refund : refunds) {
            PaymentTransaction originalTxn = findTransaction(refund.getOriginalTransactionId());
            if (originalTxn != null) {
                PaymentMethodType type = originalTxn.getPaymentMethodType();
                ReconciliationSummary summary = summaries.getOrDefault(type, new ReconciliationSummary());
                summary.setRefundCount(summary.getRefundCount() + 1);
                summary.setTotalRefundAmount(summary.getTotalRefundAmount().add(refund.getAmount()));
                summaries.put(type, summary);
            }
        }
        
        return summaries;
    }
    
    private List<ReconciliationDiscrepancy> findReconciliationDiscrepancies(List<PaymentTransaction> transactions) {
        List<ReconciliationDiscrepancy> discrepancies = new ArrayList<>();
        
        for (PaymentTransaction txn : transactions) {
            // 检查金额差异
            if (hasAmountDiscrepancy(txn)) {
                ReconciliationDiscrepancy discrepancy = new ReconciliationDiscrepancy();
                discrepancy.setTransactionId(txn.getTransactionId());
                discrepancy.setType(DiscrepancyType.AMOUNT_MISMATCH);
                discrepancy.setDescription("Amount discrepancy detected");
                discrepancies.add(discrepancy);
            }
            
            // 检查状态不一致
            if (hasStatusDiscrepancy(txn)) {
                ReconciliationDiscrepancy discrepancy = new ReconciliationDiscrepancy();
                discrepancy.setTransactionId(txn.getTransactionId());
                discrepancy.setType(DiscrepancyType.STATUS_MISMATCH);
                discrepancy.setDescription("Status discrepancy detected");
                discrepancies.add(discrepancy);
            }
        }
        
        return discrepancies;
    }
    
    private boolean hasAmountDiscrepancy(PaymentTransaction transaction) {
        // 模拟检查金额差异
        return Math.random() < 0.01; // 1%的概率有差异
    }
    
    private boolean hasStatusDiscrepancy(PaymentTransaction transaction) {
        // 模拟检查状态差异
        return Math.random() < 0.005; // 0.5%的概率有差异
    }
    
    // 辅助函数
    private void saveTransaction(PaymentTransaction transaction) {
        transactionDatabase.put(transaction.getTransactionId(), transaction);
    }
    
    private void saveRefund(RefundTransaction refund) {
        refundDatabase.put(refund.getRefundId(), refund);
    }
    
    private void updateUserBalance(String userId, BigDecimal amount, PaymentMethod paymentMethod) {
        // 更新用户相关账户余额
        System.out.println("Updating user balance: " + userId + ", amount: " + amount);
    }
    
    private void refundUserBalance(String userId, BigDecimal amount, PaymentTransaction originalTransaction) {
        // 退还用户余额
        System.out.println("Refunding user balance: " + userId + ", amount: " + amount);
    }
    
    private void recordPaymentHistory(String userId, PaymentTransaction transaction) {
        List<PaymentRecord> history = userPaymentHistory.getOrDefault(userId, new ArrayList<>());
        PaymentRecord record = new PaymentRecord();
        record.setTransactionId(transaction.getTransactionId());
        record.setAmount(transaction.getAmount());
        record.setStatus(transaction.getStatus());
        record.setCreatedAt(transaction.getCreatedAt());
        history.add(record);
        userPaymentHistory.put(userId, history);
    }
    
    private void updateOriginalTransactionForRefund(PaymentTransaction originalTransaction, BigDecimal refundAmount) {
        BigDecimal totalRefunded = getTotalRefundedAmount(originalTransaction.getTransactionId());
        if (totalRefunded.compareTo(originalTransaction.getAmount()) >= 0) {
            originalTransaction.setStatus(PaymentStatus.FULLY_REFUNDED);
        } else {
            originalTransaction.setStatus(PaymentStatus.PARTIALLY_REFUNDED);
        }
    }
    
    private void sendPaymentNotification(PaymentTransaction transaction) {
        System.out.println("Sending payment notification for transaction: " + transaction.getTransactionId());
    }
    
    private void sendRefundNotification(RefundTransaction refund) {
        System.out.println("Sending refund notification for refund: " + refund.getRefundId());
    }
}

// 支持类和枚举定义
class PaymentTransaction {
    private String transactionId;
    private String userId;
    private String orderId;
    private BigDecimal amount;
    private String currency;
    private String paymentMethodId;
    private PaymentMethodType paymentMethodType;
    private PaymentStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private String description;
    private String merchantId;
    private String externalTransactionId;
    private String failureReason;
    
    // Getters and Setters
    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getPaymentMethodId() { return paymentMethodId; }
    public void setPaymentMethodId(String paymentMethodId) { this.paymentMethodId = paymentMethodId; }
    public PaymentMethodType getPaymentMethodType() { return paymentMethodType; }
    public void setPaymentMethodType(PaymentMethodType paymentMethodType) { this.paymentMethodType = paymentMethodType; }
    public PaymentStatus getStatus() { return status; }
    public void setStatus(PaymentStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getMerchantId() { return merchantId; }
    public void setMerchantId(String merchantId) { this.merchantId = merchantId; }
    public String getExternalTransactionId() { return externalTransactionId; }
    public void setExternalTransactionId(String externalTransactionId) { this.externalTransactionId = externalTransactionId; }
    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
}

class PaymentMethod {
    private String paymentMethodId;
    private String userId;
    private PaymentMethodType type;
    private PaymentMethodStatus status;
    private String cardNumber;
    private String cvv;
    private LocalDateTime expiryDate;
    private String accountNumber;
    private String routingNumber;
    private String accountId;
    private BigDecimal creditLimit;
    private BigDecimal usedCredit;
    private BigDecimal balance;
    private String currency;
    private LocalDateTime createdAt;
    private LocalDateTime lastUsedAt;
    
    // Getters and Setters
    public String getPaymentMethodId() { return paymentMethodId; }
    public void setPaymentMethodId(String paymentMethodId) { this.paymentMethodId = paymentMethodId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public PaymentMethodType getType() { return type; }
    public void setType(PaymentMethodType type) { this.type = type; }
    public PaymentMethodStatus getStatus() { return status; }
    public void setStatus(PaymentMethodStatus status) { this.status = status; }
    public String getCardNumber() { return cardNumber; }
    public void setCardNumber(String cardNumber) { this.cardNumber = cardNumber; }
    public String getCvv() { return cvv; }
    public void setCvv(String cvv) { this.cvv = cvv; }
    public LocalDateTime getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDateTime expiryDate) { this.expiryDate = expiryDate; }
    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }
    public String getRoutingNumber() { return routingNumber; }
    public void setRoutingNumber(String routingNumber) { this.routingNumber = routingNumber; }
    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public void setCreditLimit(BigDecimal creditLimit) { this.creditLimit = creditLimit; }
    public BigDecimal getUsedCredit() { return usedCredit; }
    public void setUsedCredit(BigDecimal usedCredit) { this.usedCredit = usedCredit; }
    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getLastUsedAt() { return lastUsedAt; }
    public void setLastUsedAt(LocalDateTime lastUsedAt) { this.lastUsedAt = lastUsedAt; }
}

class PaymentAccount {
    private String accountId;
    private String userId;
    private AccountType type;
    private BigDecimal balance;
    private String currency;
    private LocalDateTime createdAt;
    private LocalDateTime lastTransactionAt;
    
    // Getters and Setters
    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public AccountType getType() { return type; }
    public void setType(AccountType type) { this.type = type; }
    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getLastTransactionAt() { return lastTransactionAt; }
    public void setLastTransactionAt(LocalDateTime lastTransactionAt) { this.lastTransactionAt = lastTransactionAt; }
}

class RefundTransaction {
    private String refundId;
    private String originalTransactionId;
    private String userId;
    private BigDecimal amount;
    private String currency;
    private String reason;
    private RefundStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    private String requestedBy;
    private String externalRefundId;
    private String failureReason;
    
    // Getters and Setters
    public String getRefundId() { return refundId; }
    public void setRefundId(String refundId) { this.refundId = refundId; }
    public String getOriginalTransactionId() { return originalTransactionId; }
    public void setOriginalTransactionId(String originalTransactionId) { this.originalTransactionId = originalTransactionId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public RefundStatus getStatus() { return status; }
    public void setStatus(RefundStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }
    public String getExternalRefundId() { return externalRefundId; }
    public void setExternalRefundId(String externalRefundId) { this.externalRefundId = externalRefundId; }
    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
}

class PaymentRecord {
    private String transactionId;
    private BigDecimal amount;
    private PaymentStatus status;
    private LocalDateTime createdAt;
    
    // Getters and Setters
    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public PaymentStatus getStatus() { return status; }
    public void setStatus(PaymentStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

// 请求和响应类
class PaymentRequest {
    private String userId;
    private String orderId;
    private BigDecimal amount;
    private String currency;
    private String paymentMethodId;
    private String description;
    private String merchantId;
    private String ipAddress;
    private String deviceFingerprint;
    
    // Getters and Setters
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getPaymentMethodId() { return paymentMethodId; }
    public void setPaymentMethodId(String paymentMethodId) { this.paymentMethodId = paymentMethodId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getMerchantId() { return merchantId; }
    public void setMerchantId(String merchantId) { this.merchantId = merchantId; }
    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
    public String getDeviceFingerprint() { return deviceFingerprint; }
    public void setDeviceFingerprint(String deviceFingerprint) { this.deviceFingerprint = deviceFingerprint; }
}

class RefundRequest {
    private String originalTransactionId;
    private BigDecimal amount;
    private String reason;
    private String requestedBy;
    
    // Getters and Setters
    public String getOriginalTransactionId() { return originalTransactionId; }
    public void setOriginalTransactionId(String originalTransactionId) { this.originalTransactionId = originalTransactionId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }
}

class PaymentResult {
    private boolean success;
    private String message;
    private String transactionId;
    private String externalTransactionId;
    
    public static PaymentResult success(String transactionId, String externalTransactionId) {
        PaymentResult result = new PaymentResult();
        result.success = true;
        result.transactionId = transactionId;
        result.externalTransactionId = externalTransactionId;
        return result;
    }
    
    public static PaymentResult failure(String message) {
        PaymentResult result = new PaymentResult();
        result.success = false;
        result.message = message;
        return result;
    }
    
    // Getters and Setters
    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }
    public String getExternalTransactionId() { return externalTransactionId; }
    public void setExternalTransactionId(String externalTransactionId) { this.externalTransactionId = externalTransactionId; }
}

class RefundResult {
    private boolean success;
    private String message;
    private String refundId;
    private String externalRefundId;
    
    public static RefundResult success(String refundId, String externalRefundId) {
        RefundResult result = new RefundResult();
        result.success = true;
        result.refundId = refundId;
        result.externalRefundId = externalRefundId;
        return result;
    }
    
    public static RefundResult failure(String message) {
        RefundResult result = new RefundResult();
        result.success = false;
        result.message = message;
        return result;
    }
    
    // Getters and Setters
    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getRefundId() { return refundId; }
    public void setRefundId(String refundId) { this.refundId = refundId; }
    public String getExternalRefundId() { return externalRefundId; }
    public void setExternalRefundId(String externalRefundId) { this.externalRefundId = externalRefundId; }
}

class PaymentProcessResult {
    private boolean success;
    private String errorMessage;
    private String externalTransactionId;
    
    public static PaymentProcessResult success(String externalTransactionId) {
        PaymentProcessResult result = new PaymentProcessResult();
        result.success = true;
        result.externalTransactionId = externalTransactionId;
        return result;
    }
    
    public static PaymentProcessResult failure(String errorMessage) {
        PaymentProcessResult result = new PaymentProcessResult();
        result.success = false;
        result.errorMessage = errorMessage;
        return result;
    }
    
    // Getters and Setters
    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getExternalTransactionId() { return externalTransactionId; }
    public void setExternalTransactionId(String externalTransactionId) { this.externalTransactionId = externalTransactionId; }
}

class RefundProcessResult {
    private boolean success;
    private String errorMessage;
    private String externalRefundId;
    
    public static RefundProcessResult success(String externalRefundId) {
        RefundProcessResult result = new RefundProcessResult();
        result.success = true;
        result.externalRefundId = externalRefundId;
        return result;
    }
    
    public static RefundProcessResult failure(String errorMessage) {
        RefundProcessResult result = new RefundProcessResult();
        result.success = false;
        result.errorMessage = errorMessage;
        return result;
    }
    
    // Getters and Setters
    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getExternalRefundId() { return externalRefundId; }
    public void setExternalRefundId(String externalRefundId) { this.externalRefundId = externalRefundId; }
}

class RiskAssessmentResult {
    private double riskScore;
    private List<String> riskFactors;
    private RiskLevel riskLevel;
    
    public boolean isHighRisk() {
        return riskLevel == RiskLevel.HIGH;
    }
    
    // Getters and Setters
    public double getRiskScore() { return riskScore; }
    public void setRiskScore(double riskScore) { this.riskScore = riskScore; }
    public List<String> getRiskFactors() { return riskFactors; }
    public void setRiskFactors(List<String> riskFactors) { this.riskFactors = riskFactors; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public void setRiskLevel(RiskLevel riskLevel) { this.riskLevel = riskLevel; }
}

class ReconciliationResult {
    private LocalDateTime reconciliationDate;
    private int totalTransactions;
    private int totalRefunds;
    private BigDecimal totalPaymentAmount;
    private BigDecimal totalRefundAmount;
    private BigDecimal netAmount;
    private Map<PaymentMethodType, ReconciliationSummary> summaryByMethod;
    private List<ReconciliationDiscrepancy> discrepancies;
    private ReconciliationStatus status;
    
    // Getters and Setters
    public LocalDateTime getReconciliationDate() { return reconciliationDate; }
    public void setReconciliationDate(LocalDateTime reconciliationDate) { this.reconciliationDate = reconciliationDate; }
    public int getTotalTransactions() { return totalTransactions; }
    public void setTotalTransactions(int totalTransactions) { this.totalTransactions = totalTransactions; }
    public int getTotalRefunds() { return totalRefunds; }
    public void setTotalRefunds(int totalRefunds) { this.totalRefunds = totalRefunds; }
    public BigDecimal getTotalPaymentAmount() { return totalPaymentAmount; }
    public void setTotalPaymentAmount(BigDecimal totalPaymentAmount) { this.totalPaymentAmount = totalPaymentAmount; }
    public BigDecimal getTotalRefundAmount() { return totalRefundAmount; }
    public void setTotalRefundAmount(BigDecimal totalRefundAmount) { this.totalRefundAmount = totalRefundAmount; }
    public BigDecimal getNetAmount() { return netAmount; }
    public void setNetAmount(BigDecimal netAmount) { this.netAmount = netAmount; }
    public Map<PaymentMethodType, ReconciliationSummary> getSummaryByMethod() { return summaryByMethod; }
    public void setSummaryByMethod(Map<PaymentMethodType, ReconciliationSummary> summaryByMethod) { this.summaryByMethod = summaryByMethod; }
    public List<ReconciliationDiscrepancy> getDiscrepancies() { return discrepancies; }
    public void setDiscrepancies(List<ReconciliationDiscrepancy> discrepancies) { this.discrepancies = discrepancies; }
    public ReconciliationStatus getStatus() { return status; }
    public void setStatus(ReconciliationStatus status) { this.status = status; }
}

class ReconciliationSummary {
    private PaymentMethodType paymentMethodType;
    private int transactionCount;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private int refundCount;
    private BigDecimal totalRefundAmount = BigDecimal.ZERO;
    
    // Getters and Setters
    public PaymentMethodType getPaymentMethodType() { return paymentMethodType; }
    public void setPaymentMethodType(PaymentMethodType paymentMethodType) { this.paymentMethodType = paymentMethodType; }
    public int getTransactionCount() { return transactionCount; }
    public void setTransactionCount(int transactionCount) { this.transactionCount = transactionCount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public int getRefundCount() { return refundCount; }
    public void setRefundCount(int refundCount) { this.refundCount = refundCount; }
    public BigDecimal getTotalRefundAmount() { return totalRefundAmount; }
    public void setTotalRefundAmount(BigDecimal totalRefundAmount) { this.totalRefundAmount = totalRefundAmount; }
}

class ReconciliationDiscrepancy {
    private String transactionId;
    private DiscrepancyType type;
    private String description;
    
    // Getters and Setters
    public String getTransactionId() { return transactionId; }
    public void setTransactionId(String transactionId) { this.transactionId = transactionId; }
    public DiscrepancyType getType() { return type; }
    public void setType(DiscrepancyType type) { this.type = type; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}

// 枚举类型
enum PaymentStatus {
    PENDING, PROCESSING, COMPLETED, FAILED, CANCELLED, PARTIALLY_REFUNDED, FULLY_REFUNDED
}

enum PaymentMethodType {
    CREDIT_CARD, DEBIT_CARD, BANK_ACCOUNT, DIGITAL_WALLET, CRYPTOCURRENCY, PREPAID_CARD
}

enum PaymentMethodStatus {
    ACTIVE, INACTIVE, EXPIRED, BLOCKED
}

enum AccountType {
    BANK_ACCOUNT, DIGITAL_WALLET, CRYPTOCURRENCY, PREPAID
}

enum RefundStatus {
    PENDING, PROCESSING, COMPLETED, FAILED, CANCELLED
}

enum RiskLevel {
    MINIMAL, LOW, MEDIUM, HIGH
}

enum ReconciliationStatus {
    SUCCESS, FAILED, PENDING
}

enum DiscrepancyType {
    AMOUNT_MISMATCH, STATUS_MISMATCH, MISSING_TRANSACTION, DUPLICATE_TRANSACTION
}