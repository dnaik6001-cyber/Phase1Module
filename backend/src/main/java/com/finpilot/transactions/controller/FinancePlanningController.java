package com.finpilot.transactions.controller;

import com.finpilot.ai.AiClient;
import com.finpilot.common.ApiResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/finance")
@PreAuthorize("hasRole('USER')")
public class FinancePlanningController {
    private final JdbcTemplate jdbc;
    private final AiClient ai;
    public FinancePlanningController(JdbcTemplate jdbc, AiClient ai) { this.jdbc = jdbc; this.ai = ai; }

    private UUID owner(String email) {
        List<UUID> ids = jdbc.query("select id from users where lower(email)=lower(?)", (rs,n)->rs.getObject(1, UUID.class), email);
        if (ids.isEmpty()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found");
        return ids.get(0);
    }
    private Map<String,Object> account(Map<String,Object> row) { return row; }

    @GetMapping("/accounts")
    public ApiResponse<List<Map<String,Object>>> accounts(Authentication auth) {
        UUID user=owner(auth.getName());
        return ApiResponse.ok(jdbc.queryForList("select id,name,type,institution,opening_balance as \"openingBalance\",currency,is_active as active from financial_accounts where user_id=? order by created_at desc",user));
    }
    @PostMapping("/accounts")
    public ApiResponse<Map<String,Object>> createAccount(Authentication auth,@RequestBody AccountRequest r) {
        UUID user=owner(auth.getName());
        if(r.name()==null||r.name().isBlank()||r.name().length()>80) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Account name is required (maximum 80 characters)");
        Set<String> types=Set.of("BANK","CASH","WALLET","CREDIT_CARD","INVESTMENT","OTHER");
        String type=r.type()==null?"OTHER":r.type().toUpperCase(Locale.ROOT);
        if(!types.contains(type)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Unsupported account type");
        BigDecimal balance=r.openingBalance()==null?BigDecimal.ZERO:r.openingBalance();
        if(balance.abs().compareTo(new BigDecimal("999999999999.99"))>0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Opening balance is too large");
        UUID id=UUID.randomUUID();
        jdbc.update("insert into financial_accounts(id,user_id,name,type,institution,opening_balance,currency) values(?,?,?,?,?,?,'INR')",id,user,r.name().trim(),type,blankToNull(r.institution()),balance);
        return ApiResponse.ok("Account created",Map.of("id",id,"name",r.name().trim(),"type",type,"openingBalance",balance,"currency","INR"));
    }
    @PutMapping("/accounts/{id}")
    public ApiResponse<Map<String,Object>> updateAccount(Authentication auth,@PathVariable UUID id,@RequestBody AccountRequest r) {
        UUID user=owner(auth.getName());
        if(r.name()==null||r.name().isBlank()||r.name().length()>80) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Account name is required (maximum 80 characters)");
        Set<String> types=Set.of("BANK","CASH","WALLET","CREDIT_CARD","INVESTMENT","OTHER");
        String type=r.type()==null?"OTHER":r.type().toUpperCase(Locale.ROOT);
        if(!types.contains(type)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Unsupported account type");
        BigDecimal balance=r.openingBalance()==null?BigDecimal.ZERO:r.openingBalance();
        int count=jdbc.update("update financial_accounts set name=?,type=?,institution=?,opening_balance=?,updated_at=now() where id=? and user_id=? and is_active=true",r.name().trim(),type,blankToNull(r.institution()),balance,id,user);
        if(count==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Account not found");
        return ApiResponse.ok("Account updated",Map.of("id",id,"name",r.name().trim(),"type",type,"openingBalance",balance,"currency","INR"));
    }
    @DeleteMapping("/accounts/{id}")
    public ApiResponse<Void> deleteAccount(Authentication auth,@PathVariable UUID id) {
        int count=jdbc.update("update financial_accounts set is_active=false,updated_at=now() where id=? and user_id=?",id,owner(auth.getName()));
        if(count==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Account not found");
        return ApiResponse.ok("Account archived",null);
    }

    @GetMapping("/budgets")
    public ApiResponse<List<Map<String,Object>>> budgets(Authentication auth,@RequestParam(required=false) String month) {
        UUID user=owner(auth.getName()); YearMonth ym=parseMonth(month);
        return ApiResponse.ok(jdbc.queryForList("select b.id,b.category_id as \"categoryId\",c.name as \"categoryName\",b.month,b.amount,b.currency from monthly_budgets b join transaction_categories c on c.id=b.category_id where b.user_id=? and b.month=? order by c.name",user,ym.atDay(1)));
    }
    @PutMapping("/budgets")
    public ApiResponse<Map<String,Object>> saveBudget(Authentication auth,@RequestBody BudgetRequest r) {
        UUID user=owner(auth.getName()); YearMonth ym=parseMonth(r.month());
        if(r.amount()==null||r.amount().signum()<=0||r.amount().compareTo(new BigDecimal("999999999999.99"))>0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Budget must be a positive amount");
        List<String> valid=jdbc.query("select type from transaction_categories where id=? and (user_id is null or user_id=?)",(rs,n)->rs.getString(1),r.categoryId(),user);
        if(valid.isEmpty()||!"EXPENSE".equals(valid.get(0))) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose one of your expense categories");
        UUID id=UUID.randomUUID();
        jdbc.update("insert into monthly_budgets(id,user_id,category_id,month,amount,currency) values(?,?,?,?,?,'INR') on conflict(user_id,category_id,month) do update set amount=excluded.amount,updated_at=now()",id,user,r.categoryId(),ym.atDay(1),r.amount());
        return ApiResponse.ok("Budget saved",Map.of("categoryId",r.categoryId(),"month",ym.toString(),"amount",r.amount(),"currency","INR"));
    }
    @DeleteMapping("/budgets/{id}")
    public ApiResponse<Void> deleteBudget(Authentication auth,@PathVariable UUID id) {
        int count=jdbc.update("delete from monthly_budgets where id=? and user_id=?",id,owner(auth.getName()));
        if(count==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Budget not found");
        return ApiResponse.ok("Budget deleted",null);
    }

    @GetMapping("/insights")
    public ApiResponse<Map<String,Object>> insights(Authentication auth,@RequestParam(required=false) String month) {
        UUID user=owner(auth.getName()); YearMonth ym=parseMonth(month);
        List<Map<String,Object>> totals=jdbc.queryForList("""
            select c.name as category, coalesce(sum(t.amount),0) as spent,
                   coalesce((select b.amount from monthly_budgets b where b.user_id=? and b.category_id=c.id and b.month=?),0) as budget
            from transaction_categories c left join financial_transactions t on t.category_id=c.id and t.user_id=? and t.type='EXPENSE' and t.transaction_date between ? and ?
            where c.type='EXPENSE' and (c.user_id is null or c.user_id=?) group by c.id,c.name order by spent desc
            """,user,ym.atDay(1),user,ym.atDay(1),ym.atEndOfMonth(),user);
        BigDecimal income=scalar("select coalesce(sum(amount),0) from financial_transactions where user_id=? and type='INCOME' and transaction_date between ? and ?",user,ym.atDay(1),ym.atEndOfMonth());
        BigDecimal expenses=scalar("select coalesce(sum(amount),0) from financial_transactions where user_id=? and type='EXPENSE' and transaction_date between ? and ?",user,ym.atDay(1),ym.atEndOfMonth());
        BigDecimal budgetTotal=totals.stream().map(x->(BigDecimal)x.get("budget")).reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal over=totals.stream().map(x->((BigDecimal)x.get("spent")).subtract((BigDecimal)x.get("budget")).max(BigDecimal.ZERO)).reduce(BigDecimal.ZERO,BigDecimal::add);
        String prompt="You are FinPilot, an educational personal-finance assistant. Based only on these aggregate INR figures for "+ym+": income="+income+", expenses="+expenses+", net="+income.subtract(expenses)+", total category budgets="+budgetTotal+", category spending="+totals+". Give 3 concise practical observations and 3 next steps. Do not recommend specific securities, promise returns, or claim certainty. State this is educational, not professional financial advice.";
        String narrative;
        try { narrative=ai.complete(prompt); } catch(Exception ex) { narrative="Your recorded income is ₹"+income+" and expenses are ₹"+expenses+". "+(expenses.compareTo(income)>0?"Your recorded expenses exceed income; review discretionary spending first.":"You have a positive recorded cash flow; consider assigning part of the surplus to emergency savings and planned goals.")+" Review categories approaching or exceeding their budgets. AI narrative is unavailable until an LLM provider is configured."; }
        return ApiResponse.ok(Map.of("month",ym.toString(),"income",income,"expenses",expenses,"net",income.subtract(expenses),"budgetTotal",budgetTotal,"overBudgetTotal",over,"categories",totals,"narrative",narrative,"currency","INR"));
    }
    private BigDecimal scalar(String sql,Object... args) { return jdbc.queryForObject(sql,BigDecimal.class,args); }
    private YearMonth parseMonth(String value) { try{return value==null?YearMonth.now():YearMonth.parse(value);}catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Month must use YYYY-MM format");} }
    private String blankToNull(String s) { return s==null||s.isBlank()?null:s.trim(); }
    public record AccountRequest(String name,String type,String institution,BigDecimal openingBalance) {}
    public record BudgetRequest(UUID categoryId,String month,BigDecimal amount) {}
}
