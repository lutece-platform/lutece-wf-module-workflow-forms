/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.forms.web.task;

import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.forms.business.Form;
import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.service.FormsResourceIdService;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.rbac.RBACService;
import fr.paris.lutece.portal.service.workgroup.AdminWorkgroupService;
import fr.paris.lutece.util.ReferenceItem;
import fr.paris.lutece.util.ReferenceList;

/**
 * Forms, steps and questions an administrator may use in the configuration of the edit tasks: the forms he may modify in plugin-forms (RBAC
 * permission MODIFY on the form and its workgroup, as the forms screens check them), their steps and the questions of these steps
 */
public final class TaskFormAccess
{
    /**
     * Private constructor
     */
    private TaskFormAccess( )
    {
    }

    /**
     * Whether a user may use a form in a task configuration
     *
     * @param form
     *            the form
     * @param user
     *            the administrator
     * @return true if he has the permission MODIFY on the form and belongs to its workgroup
     */
    public static boolean isFormAuthorized( Form form, AdminUser user )
    {
        return form != null && user != null
                && RBACService.isAuthorized( Form.RESOURCE_TYPE, String.valueOf( form.getId( ) ), FormsResourceIdService.PERMISSION_MODIFY, (User) user )
                && AdminWorkgroupService.isAuthorized( form, (User) user );
    }

    /**
     * The forms the administrator of the request may use
     *
     * @param request
     *            the request
     * @return the reference list of these forms
     */
    public static ReferenceList getAuthorizedForms( HttpServletRequest request )
    {
        AdminUser user = AdminUserService.getAdminUser( request );
        ReferenceList listAuthorized = new ReferenceList( );

        for ( ReferenceItem item : FormHome.getFormsReferenceList( ) )
        {
            if ( StringUtils.isNumeric( item.getCode( ) ) && isFormAuthorized( FormHome.findByPrimaryKey( Integer.parseInt( item.getCode( ) ) ), user ) )
            {
                listAuthorized.add( item );
            }
        }

        return listAuthorized;
    }

    /**
     * The form of a request parameter, if the administrator of the request may use it
     *
     * @param strIdForm
     *            the id of the form
     * @param request
     *            the request
     * @return the form, or null if the id is invalid, the form missing or not authorized
     */
    public static Form getAuthorizedForm( String strIdForm, HttpServletRequest request )
    {
        if ( !StringUtils.isNumeric( strIdForm ) || strIdForm.length( ) > 9 )
        {
            return null;
        }

        Form form = FormHome.findByPrimaryKey( Integer.parseInt( strIdForm ) );

        return isFormAuthorized( form, AdminUserService.getAdminUser( request ) ) ? form : null;
    }

    /**
     * Whether the form already chosen in a configuration is still usable by the administrator of the request
     *
     * @param form
     *            the form, possibly null
     * @param request
     *            the request
     * @return true if it is authorized
     */
    public static boolean isFormAuthorized( Form form, HttpServletRequest request )
    {
        return form != null && isFormAuthorized( FormHome.findByPrimaryKey( form.getId( ) ), AdminUserService.getAdminUser( request ) );
    }

    /**
     * The step of a request parameter, if it belongs to the chosen form
     *
     * @param strIdStep
     *            the id of the step
     * @param form
     *            the chosen form
     * @return the step, or null
     */
    public static Step getStepOfForm( String strIdStep, Form form )
    {
        if ( form == null || !StringUtils.isNumeric( strIdStep ) || strIdStep.length( ) > 9 )
        {
            return null;
        }

        Step step = StepHome.findByPrimaryKey( Integer.parseInt( strIdStep ) );

        return ( step != null && step.getIdForm( ) == form.getId( ) ) ? step : null;
    }

    /**
     * The question of a request parameter, if it belongs to the chosen step
     *
     * @param strIdQuestion
     *            the id of the question
     * @param step
     *            the chosen step
     * @return the question, or null
     */
    public static Question getQuestionOfStep( String strIdQuestion, Step step )
    {
        if ( step == null || !StringUtils.isNumeric( strIdQuestion ) || strIdQuestion.length( ) > 9 )
        {
            return null;
        }

        Question question = QuestionHome.findByPrimaryKey( Integer.parseInt( strIdQuestion ) );

        return ( question != null && question.getIdStep( ) == step.getId( ) ) ? question : null;
    }
}
